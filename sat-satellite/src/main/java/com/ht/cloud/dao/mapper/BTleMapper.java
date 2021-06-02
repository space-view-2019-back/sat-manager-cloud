package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.BTle;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.vo.QueryBtleConditionVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-01
 */
public interface BTleMapper extends BaseMapper<BTle> {


    List<BTle> getByTime(Long satelliteId, LocalDateTime time, Integer count);


    List<BTle> listPaging(Page<BTle> page, @Param("query") QueryBtleConditionVo query);

}
