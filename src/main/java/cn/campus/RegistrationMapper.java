package cn.campus;

import cn.campus.Models.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

@Mapper
public interface RegistrationMapper extends BaseMapper<Registration> {
    @Select("""
        SELECT r.id, r.activity_id, r.student_id, s.student_no, s.name, r.created_at
        FROM registration r JOIN student s ON r.student_id = s.id
        WHERE r.activity_id = #{activityId}
        ORDER BY r.created_at DESC, r.id DESC
        """)
    Page<Member> members(Page<Member> page, @Param("activityId") long activityId);

    @Select("SELECT student_id FROM registration WHERE activity_id=#{a} AND student_id=#{s} FOR UPDATE")
    Long findLocked(@Param("a") long activityId, @Param("s") long studentId);

    @Delete("DELETE FROM registration WHERE activity_id=#{a} AND student_id=#{s}")
    int remove(@Param("a") long activityId, @Param("s") long studentId);
}
