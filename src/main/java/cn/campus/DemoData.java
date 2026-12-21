package cn.campus;

import cn.campus.Models.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "campus.seed", havingValue = "true")
class DemoData implements ApplicationRunner {
    private final CampusService service;
    DemoData(CampusService service) {
        this.service = service;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (service.students(1, 1).total() != 0 || service.search("", "", null, 1, 1).total() != 0) return;
        String[] names = {"陈一禾", "林沐", "周野", "李思齐", "苏晓", "余乐", "赵然", "沈可"};
        long[] ids = new long[names.length];
        for (int i = 0; i < names.length; i++) {
            ids[i] = service.createStudent(new StudentInput("2024" + (1001 + i), names[i])).id;
        }
        add("校园夜跑计划", "运动", "东区田径场", 20, ids, 3);
        add("春季摄影作品分享", "艺术", "艺术中心 203", 10, ids, 0);
        var closed = new ActivityInput("旧书交换市集", "公益", "图书馆南广场", 30, Status.CLOSED);
        service.create(closed);
        add("羽毛球双打体验", "运动", "体育馆 2 号场", 4, ids, 4);
        add("木刻版画工作坊", "艺术", "创意工坊 101", 8, ids, 3);
        add("开源社区见面会", "技术", "信息楼 305", 12, ids, 2);
        add("校园植物观察", "自然", "植物园北门", 10, ids, 0);
        add("Java 后端实战沙龙", "技术", "计算机学院 A201", 6, ids, 5);
    }

    private void add(String title, String category, String location, int capacity, long[] students, int count) {
        var activity = service.create(new ActivityInput(title, category, location, capacity, Status.OPEN));
        for (int i = 0; i < count; i++) service.register(activity.id, students[i]);
    }
}
