package cn.campus;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "campus.seed=false")
class CampusTest {
    @Autowired TestRestTemplate client;
    @Autowired JdbcTemplate jdbc;

    private JsonNode request(HttpMethod method, String path, Object input, int expected) {
        var result = client.exchange("/api/" + path, method, new HttpEntity<>(input), JsonNode.class);
        assertEquals(expected, result.getStatusCode().value(), path + " " + result.getBody());
        return result.getBody();
    }

    private JsonNode get(String path) {
        return request(HttpMethod.GET, path, null, 200);
    }

    private long student() {
        String no = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        return request(HttpMethod.POST, "students", Map.of("name","同学","studentNo",no),201).get("id").asLong();
    }

    private Object form(String title, int capacity, String status) {
        return Map.of("title", title, "location","教室", "category","技术", "capacity",capacity, "status",status);
    }

    private String activity(String title, int n) {
        var result = request(HttpMethod.POST, "activities", form(title,n,"OPEN"), 201);
        return "activities/" + result.get("id").asLong();
    }

    private void invariant(String path, int count, int remaining) {
        var stats = get(path + "/stats");
        assertEquals(count, stats.get("registered").asInt());
        assertEquals(remaining, stats.get("remaining").asInt());
        assertEquals(count + remaining, stats.get("capacity").asInt());
        assertEquals(count, jdbc.queryForObject("SELECT COUNT(*) FROM registration WHERE activity_id=?",
                Integer.class, stats.get("activityId").asLong()));
    }

    @Test
    void duplicateRollsBackPreviousDebit() {
        String path = activity("回滚", 3);
        long id = student();
        var body = Map.of("studentId", id);
        request(HttpMethod.POST, path + "/registrations", body, 201);
        var conflict = request(HttpMethod.POST, path + "/registrations", body, 409);
        assertEquals("ALREADY_REGISTERED", conflict.get("code").asText());
        invariant(path, 1, 2);
    }

    @Test
    void cancelOnceAndDeleteSafely() {
        String path = activity("取消", 1);
        long id = student();
        String url = path + "/registrations";
        request(HttpMethod.POST, url, Map.of("studentId", id), 201);
        request(HttpMethod.DELETE, path, null, 409);
        request(HttpMethod.DELETE, url + "/" + id, null, 204);
        request(HttpMethod.DELETE, url + "/" + id, null, 404);
        invariant(path, 0, 1);
        request(HttpMethod.POST, url, Map.of("studentId", id), 201);
        request(HttpMethod.DELETE, url + "/" + id, null, 204);
        request(HttpMethod.DELETE, path, null, 204);
        request(HttpMethod.GET, path, null, 404);
    }

    @Test
    void searchAndRosterPagination() {
        String term = "搜索" + System.nanoTime();
        activity(term, 5);
        String path = activity(term, 5);
        var results = get("activities?keyword=" + term + "&category=技术&status=OPEN&page=2&size=1");
        assertEquals(2, results.get("total").asInt());
        assertEquals(1, results.get("records").size());
        assertEquals(0, get("activities?keyword=" + term + "&status=CLOSED").get("total").asInt());
        for (int i=0;i<2;i++) request(HttpMethod.POST,path+"/registrations",Map.of("studentId",student()),201);
        var list = get(path + "/registrations?page=2&size=1");
        assertEquals(2, list.get("total").asInt());
        assertEquals("同学", list.get("records").get(0).get("name").asText());
        assertTrue(get("students?page=1&size=1").get("total").asInt() > 0);
    }

    @Test
    void validationAndMissingRows() {
        request(HttpMethod.POST,"activities",form("",0,"OPEN"),400);
        request(HttpMethod.GET,"activities?size=101",null,400);
        request(HttpMethod.GET,"activities?page=0",null,400);
        request(HttpMethod.GET,"activities?status=UNKNOWN",null,400);
        String path = activity("校验",1);
        request(HttpMethod.POST,path+"/registrations",Map.of(),400);
        request(HttpMethod.POST,path+"/registrations",Map.of("studentId",-1),400);
        request(HttpMethod.POST,path+"/registrations",Map.of("studentId",Long.MAX_VALUE),404);
        request(HttpMethod.POST,"activities/9223372036854775807/registrations",Map.of("studentId",student()),404);
        invariant(path,0,1);
    }

    @Test
    void editsKeepOccupiedPlaces() {
        String path = activity("编辑", 2);
        for (int i=0;i<2;i++) request(HttpMethod.POST,path+"/registrations",Map.of("studentId",student()),201);
        request(HttpMethod.PUT,path,form("改名",1,"OPEN"),409);
        request(HttpMethod.PUT,path,form("改名",5,"CLOSED"),200);
        request(HttpMethod.POST,path+"/registrations",Map.of("studentId",student()),409);
        invariant(path,2,3);
        request(HttpMethod.PUT,path,form("改名",5,"OPEN"),200);
        request(HttpMethod.POST,path+"/registrations",Map.of("studentId",student()),201);
        invariant(path,3,2);
    }

    @Test
    void eightStudentsLastSeat() throws Exception {
        String path = activity("争最后一个名额", 1);
        race(path, false, "FULL");
        invariant(path,1,0);
    }

    @Test
    void eightRequestsSameStudent() throws Exception {
        String path = activity("重复提交", 10);
        race(path, true, "ALREADY_REGISTERED");
        invariant(path,1,9);
    }

    private void race(String path, boolean same, String expectedError) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(8);
        var gate = new CyclicBarrier(8);
        List<Future<ResponseEntity<JsonNode>>> futures = new ArrayList<>();
        try {
            long first = student();
            for (int i=0;i<8;i++) {
                long id = same || i == 0 ? first : student();
                futures.add(executor.submit(() -> {
                    gate.await(15, TimeUnit.SECONDS);
                    return client.postForEntity("/api/"+path+"/registrations", Map.of("studentId", id), JsonNode.class);
                }));
            }
            int success = 0;
            for (var future: futures) {
                var result = future.get(20, TimeUnit.SECONDS);
                if (result.getStatusCode().value() == 201) success++;
                else {
                    assertEquals(409, result.getStatusCode().value());
                    assertEquals(expectedError, result.getBody().get("code").asText());
                }
            }
            assertEquals(1,success);
        } finally {
            executor.shutdownNow();
        }
    }
}
