package cn.campus;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.campus.Models.Student;

@Mapper
public interface StudentMapper extends BaseMapper<Student> {}
