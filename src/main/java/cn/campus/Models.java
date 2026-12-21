package cn.campus;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.metadata.IPage;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class Models {
    private Models() {}

    @TableName("student")
    public static class Student {
        @TableId(type = IdType.AUTO) public Long id;
        public String studentNo;
        public String name;
    }

    @TableName("activity")
    public static class Activity {
        @TableId(type = IdType.AUTO) public Long id;
        public String title;
        public String category;
        public String location;
        public Integer capacity;
        public Integer remaining;
        public String status;
    }

    @TableName("registration")
    public static class Registration {
        @TableId(type = IdType.AUTO) public Long id;
        public Long activityId;
        public Long studentId;
    }

    public record StudentInput(
        @NotBlank @Pattern(regexp = "[0-9A-Za-z_-]{1,24}") String studentNo,
        @NotBlank @Size(max = 40) String name) {}

    public enum Status { OPEN, CLOSED }

    public record ActivityInput(
        @NotBlank @Size(max = 80) String title,
        @NotBlank @Size(max = 24) String category,
        @NotBlank @Size(max = 80) String location,
        @NotNull @Min(1) @Max(100000) Integer capacity,
        @NotNull Status status) {}

    public record Signup(@NotNull @Positive Long studentId) {}
    public record Member(long id, long activityId, long studentId, String studentNo,
                         String name, LocalDateTime createdAt) {}
    public record Stats(long activityId, int capacity, int remaining, long registered) {}
    public record Results<T>(long page, long size, long total, List<T> records) {
        static <T> Results<T> from(IPage<T> p) {
            return new Results<>(p.getCurrent(), p.getSize(), p.getTotal(), p.getRecords());
        }
    }
}
