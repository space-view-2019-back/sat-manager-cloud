package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BDingTalkRobot;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface IBDingTalkRobotService extends IService<BDingTalkRobot> {

    IPage<BDingTalkRobot> listWithDetailPaging(Page<BDingTalkRobot> pageInfo,
                                               LambdaQueryWrapper<BDingTalkRobot> queryWrapper);

}
