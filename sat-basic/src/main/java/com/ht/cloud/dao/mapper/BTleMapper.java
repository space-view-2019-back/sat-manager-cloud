package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.vo.QueryBtleConditionVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
 */
public interface BTleMapper extends BaseMapper<BTle> {
    List<BTle> getByTime(Long satelliteId, LocalDateTime time, Integer count);


    IPage<BTle> listPaging(Page<BTle> page, @Param("query") QueryBtleConditionVO query);
}
