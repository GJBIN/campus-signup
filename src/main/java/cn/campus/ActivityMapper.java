package cn.campus;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import cn.campus.Models.*;

@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {
    @Select("SELECT * FROM activity WHERE id = #{id} FOR UPDATE")
    Activity lock(long id);

    @Update("""
        UPDATE activity SET remaining = remaining - 1
        WHERE id = #{id} AND status = 'OPEN' AND remaining > 0
        """)
    int reserve(long id);

    @Update("UPDATE activity SET remaining = remaining + 1 WHERE id = #{id} AND remaining < capacity")
    int release(long id);

    @Select("""
        SELECT a.id AS activity_id, a.capacity, a.remaining, COUNT(r.id) AS registered
          FROM activity a LEFT JOIN registration r ON a.id = r.activity_id
         WHERE a.id = #{id}
         GROUP BY a.id, a.capacity, a.remaining
        """)
    Stats statistics(long id);
}
