package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SDingTalkLogMapper;
import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.service.ISDingTalkLogService;
import com.ht.cloud.vo.QueryServiceLogVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
@Service
public class SDingTalkLogServiceImpl extends ServiceImpl<SDingTalkLogMapper, SDingTalkLog> implements ISDingTalkLogService {

    @Autowired
    private SDingTalkLogMapper dingTalkLogMapper;

    @Override
    public List<SDingTalkLog> queryDingTalkLog(Page<SDingTalkLog> page, QueryServiceLogVo query) {
        return dingTalkLogMapper.queryDingTalkLog(page,query);
    }
}
