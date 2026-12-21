package cn.campus;

import cn.campus.ApiErrors.Problem;
import cn.campus.Models.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class CampusService {
    private final StudentMapper students;
    private final ActivityMapper activities;
    private final RegistrationMapper registrations;

    public CampusService(StudentMapper students, ActivityMapper activities, RegistrationMapper registrations) {
        this.students = students;
        this.activities = activities;
        this.registrations = registrations;
    }

    public Student createStudent(StudentInput input) {
        Student student = new Student();
        student.name = input.name().strip();
        student.studentNo = input.studentNo();
        try {
            students.insert(student);
        } catch (DuplicateKeyException e) {
            throw new Problem(409, "STUDENT_EXISTS", "学号已存在");
        }
        return student;
    }

    public Results<Student> students(int page, int size) {
        return Results.from(students.selectPage(new Page<>(page, size),
            new QueryWrapper<Student>().orderByAsc("id")));
    }

    public Results<Activity> search(String keyword, String category, Status status, int page, int size) {
        var query = new QueryWrapper<Activity>()
            .like(StringUtils.hasText(keyword), "title", keyword.strip())
            .eq(StringUtils.hasText(category), "category", category.strip())
            .eq(status != null, "status", status)
            .orderByDesc("id");
        return Results.from(activities.selectPage(new Page<>(page, size), query));
    }

    public Activity get(long id) {
        return required(activities.selectById(id));
    }

    private <T> T required(T value) {
        if (value == null) throw new Problem(404, "ACTIVITY_NOT_FOUND", "活动不存在");
        return value;
    }

    private void copy(Activity activity, ActivityInput input, int occupied) {
        if (input.capacity() < occupied) {
            throw new Problem(409, "CAPACITY_TOO_SMALL", "容量不能低于已报名人数");
        }
        activity.title = input.title().strip();
        activity.category = input.category().strip();
        activity.location = input.location().strip();
        activity.capacity = input.capacity();
        activity.remaining = input.capacity() - occupied;
        activity.status = input.status().name();
    }

    public Activity create(ActivityInput input) {
        Activity activity = new Activity();
        copy(activity, input, 0);
        activities.insert(activity);
        return activity;
    }

    @Transactional
    public Activity edit(long id, ActivityInput input) {
        Activity activity = required(activities.lock(id));
        copy(activity, input, activity.capacity - activity.remaining);
        activities.updateById(activity);
        return activity;
    }

    @Transactional
    public void delete(long id) {
        Activity activity = required(activities.lock(id));
        if (!activity.capacity.equals(activity.remaining)) {
            throw new Problem(409, "HAS_REGISTRATIONS", "已有报名记录，请先取消报名或关闭活动");
        }
        activities.deleteById(id);
    }

    private Problem duplicate() {
        return new Problem(409, "ALREADY_REGISTERED", "该同学已经报名");
    }

    @Transactional
    public Registration register(long activityId, long studentId) {
        if (students.selectById(studentId) == null) {
            throw new Problem(404, "STUDENT_NOT_FOUND", "学生不存在");
        }
        // 条件更新本身是原子操作，所有写入路径都先锁活动行，再修改报名表。
        if (activities.reserve(activityId) == 0) {
            Activity activity = required(activities.lock(activityId));
            if (registrations.findLocked(activityId, studentId) != null) throw duplicate();
            if ("CLOSED".equals(activity.status)) throw new Problem(409, "CLOSED", "报名已关闭");
            throw new Problem(409, "FULL", "活动名额已满");
        }
        Registration registration = new Registration();
        registration.studentId = studentId;
        registration.activityId = activityId;
        try {
            registrations.insert(registration);
        } catch (DuplicateKeyException e) {
            // 抛出运行时异常离开事务，回滚此前已扣减的名额。
            throw duplicate();
        }
        return registration;
    }

    @Transactional
    public void cancel(long activityId, long studentId) {
        required(activities.lock(activityId));
        if (registrations.remove(activityId, studentId) == 0) {
            throw new Problem(404, "REGISTRATION_NOT_FOUND", "未找到这条报名记录");
        }
        if (activities.release(activityId) != 1) throw new IllegalStateException("名额与记录不一致");
    }

    @Transactional(readOnly = true)
    public Results<Member> members(long id, int page, int size) {
        get(id);
        return Results.from(registrations.members(new Page<>(page, size), id));
    }

    public Stats statistics(long id) {
        return required(activities.statistics(id));
    }
}
