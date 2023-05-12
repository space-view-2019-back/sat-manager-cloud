package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.SInstructionUpdateLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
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



    List<SInstructionUpdateLog> getLastLogList(@Param("updateIdList") List<Long> updateIdList, @Param("operateType") Integer operateType);

}
