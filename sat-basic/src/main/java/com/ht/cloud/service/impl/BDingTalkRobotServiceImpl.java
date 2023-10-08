package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BDingTalkRobotMapper;
import com.ht.cloud.model.entity.BDingTalkRobot;
import com.ht.cloud.service.IBDingTalkRobotService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
@Service
public class BDingTalkRobotServiceImpl extends ServiceImpl<BDingTalkRobotMapper, BDingTalkRobot> implements IBDingTalkRobotService {

    @Autowired
    BDingTalkRobotMapper dingTalkRobotMapper;

    @Override
    public IPage<BDingTalkRobot> listWithDetailPaging(Page<BDingTalkRobot> pageInfo,
                                                      LambdaQueryWrapper<BDingTalkRobot> queryWrapper) {
        return dingTalkRobotMapper.listWithDetailPaging(pageInfo, queryWrapper);
    }

}
