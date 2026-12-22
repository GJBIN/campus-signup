package cn.campus;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Opt-in HTTP integration test. Use a dedicated test database.
 * This tests seat accounting after concurrent submissions, not throughput.
 */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties="campus.seed=false")
class QuotaConsistencyIT {
    @Autowired TestRestTemplate client;
    @Autowired JdbcTemplate jdbc;
    static final int CLIENTS = 16;
    static final int ROUNDS = 50;

    private long create(String resource, Object body) {
        var res = client.postForEntity("/api/" + resource, body, JsonNode.class);
        assertEquals(201, res.getStatusCode().value());
        return Objects.requireNonNull(res.getBody()).required("id").asLong();
    }

    @Test
    void concurrentAccounting() throws Exception {
        var directory = Path.of("target");
        Files.createDirectories(directory);
        String version;
        try (var conn = Objects.requireNonNull(jdbc.getDataSource()).getConnection()) {
            var meta = conn.getMetaData();
            if ("MySQL".equals(meta.getDatabaseProductName()))
                assertTrue(conn.getCatalog().endsWith("_test"), "Use a dedicated *_test schema");
            version = meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion();
        }
        long[] students = new long[CLIENTS];
        for (int i=0; i<CLIENTS; i++) {
            String no = UUID.randomUUID().toString().replace("-", "").substring(0,20);
            students[i] = create("students", Map.of("name","测试学员","studentNo",no));
        }
        Path csv = directory.resolve("quota-check.csv");
        var pool = Executors.newFixedThreadPool(CLIENTS);
        try (var writer = Files.newBufferedWriter(csv, StandardCharsets.UTF_8)) {
            writer.write("database,scenario,round,requests,created,expected_conflicts,capacity,rows,remaining,consistent\n");
            int failures = 0;
            for (var same : List.of(false, true)) {
                String scenario = same ? "one_student" : "last_seat";
                String expected = same ? "ALREADY_REGISTERED" : "FULL";
                int capacity = same ? CLIENTS : 1;
                for (int round=1; round<=ROUNDS; round++) {
                    long id = create("activities", Map.of("title",scenario + round,"status","OPEN",
                        "category","技术","location","培训室","capacity",capacity));
                    String url = "/api/activities/" + id + "/registrations";
                    var gate = new CyclicBarrier(CLIENTS);
                    List<Future<String>> responses = new ArrayList<>();
                    for(int i=0; i<CLIENTS; i++) {
                        long student = students[same ? 0 : i];
                        responses.add(pool.submit(() -> {
                            gate.await(20,TimeUnit.SECONDS);
                            var r = client.postForEntity(url, Map.of("studentId",student),JsonNode.class);
                            if (r.getStatusCode().value()==201) return "created";
                            if (r.getStatusCode().value()==409 && r.getBody()!=null)
                                return r.getBody().path("code").asText();
                            return "unexpected";
                        }));
                    }
                    int created=0, conflicts=0;
                    for (var result: responses) {
                        String code = result.get(45,TimeUnit.SECONDS);
                        if ("created".equals(code)) created++;
                        if (expected.equals(code)) conflicts++;
                    }
                    int rows = jdbc.queryForObject("SELECT COUNT(*) FROM registration WHERE activity_id=?",Integer.class,id);
                    int remaining = jdbc.queryForObject("SELECT remaining FROM activity WHERE id=?",Integer.class,id);
                    boolean ok = rows==1 && created==1 && conflicts==CLIENTS-1 && remaining==capacity-1;
                    writer.write(String.join(",",version,scenario,""+round,""+CLIENTS,""+created,
                        ""+conflicts,""+capacity,""+rows,""+remaining,""+ok)+"\n");
                    writer.flush();
                    if (!ok) failures++;
                }
            }
            assertEquals(0, failures);
        } finally {
            pool.shutdownNow();
        }
    }
}
