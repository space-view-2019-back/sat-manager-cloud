package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.vo.QueryServiceLogVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface SDingTalkLogMapper extends BaseMapper<SDingTalkLog> {

    List<SDingTalkLog> queryDingTalkLog(Page<SDingTalkLog>page, @Param("query") QueryServiceLogVo query);
}
