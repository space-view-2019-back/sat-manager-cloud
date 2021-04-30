package com.ht.cloud.service.impl;

import ch.qos.logback.core.db.dialect.DBUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.thread.ThreadUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.dao.mapper.BTleMapper;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTleService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.RegexUtil;
import org.omg.CORBA.PRIVATE_MEMBER;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.TimeScalesFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-30
 */
@Service
public class BTleServiceImpl extends ServiceImpl<BTleMapper, BTle> implements IBTleService {
    @Autowired
    private BTleMapper tleMapper;
    @Autowired
    IRedisService redisService;


    @Override
    public BTle getLatestTleBySatelliteId(Long satelliteId) {
        /* 优先缓存中获取 */
        BTle tle = (BTle) redisService.get(Long.toString(satelliteId));
        /* 缓存中没有数据则从数据库中获取 */
        if (tle == null) {
            tle = this.lambdaQuery().eq(BTle::getSatelliteId, satelliteId)
                    .orderByDesc(BTle::getInsertTime).last("limit 1 offset 0").one();
        }
        return tle;
    }

    @Override
    public List<BTle> getTleByCondition(Long satelliteId, LocalDateTime time, Integer count) {
        List<BTle> tles = tleMapper.getByTime(satelliteId, time, count);
        return tles;
    }

    @Override
    public List<BTle> listWithTlePaging(Page<BTle> pageInfo, LambdaQueryWrapper<BTle> queryWrapper) {
        return tleMapper.listWithTlePaging(pageInfo,queryWrapper);
    }
}
