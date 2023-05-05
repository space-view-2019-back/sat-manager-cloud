package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.SInstructionUpdateLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2023-03-02
 */
public interface SInstructionUpdateLogMapper extends BaseMapper<SInstructionUpdateLog> {


    @Select("<script> SELECT * from s_instruction_update_log where id in( " +
            "select max(id) from s_instruction_update_log " +
            "where ins_id  in " +
             " <foreach collection='updateIdList' item='id' open='(' separator=',' close=')'>"+
             " #{id}" + " </foreach>" +
            " and before_ins_info is not null"
            + " group by ins_id) "
            + "</script>")
    List<SInstructionUpdateLog> getLastLogList(List<Long> updateIdList, Integer operateType);

}
