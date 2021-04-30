package com.ht.cloud.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.PageBO;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 两行数相关Controller
 */
@Slf4j
@RestController
@RequestMapping("bTle")
@RefreshScope
public class BTleController {

    @Autowired
    IBTleService tleService;

    /**
     * 根据卫星ID和用户指定时间查询最近的两行数
     *
     * @param satelliteId 卫星ID
     * @return 两行数数据
     */
    @RequestMapping(value = "/getRecentBySatelliteId")
    public CommonResponse<List<BTle>> getRecentBySatelliteId(Long satelliteId, String timeStr, Integer count) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime time = LocalDateTime.parse(timeStr, df);
        List<BTle> tles = tleService.getTleByCondition(satelliteId, time, count);
        return CommonResponse.success(tles);
    }

    /**
     * 新增一条两行数,适用于操作人员手动新增数据
     *
     * @param tle 入库或修改的两行数
     * @return 执行结果
     */
    @RequestMapping(value = "/saveOrUpdate")
    public CommonResponse<String> save(@RequestBody BTle tle) {
        Long id = tle.getId();
        if (null == id) {
            tleService.save(tle);
            return CommonResponse.success("新增成功");
        } else {
            tleService.updateById(tle);
            return CommonResponse.success("更新卫星:" + tle.getName() + " 的轨道信息成功");
        }
    }

    /**
     * 根据id删除两行数
     *
     * @param id 被删除的两行数id
     * @return 删除两行数结果
     */
    @RequestMapping(value = "/delete")
    public CommonResponse<String> delete(Long id) {
        tleService.removeById(id);
        return CommonResponse.success("删除id为" + id + "的数据成功");
    }

    /**
     * 分页查询指定时间段内的两行数
     *
     * @param satelliteId    卫星id
     * @param searchTimeType 时间类型   1-插入时间 2-tle时间
     * @param timeRange      时间范围数组
     * @param page1           分页参数
     * @return
     */
    @RequestMapping(value = "/queryListByPaging")
    public CommonResponse<List<BTle>> query(@RequestParam("satelliteId") Long satelliteId,
                                            @RequestParam("searchTimeType") Integer searchTimeType,
                                            @RequestParam("timeRange") String timeRange,
                                            @RequestBody PageBO page1
    ) {
        //获取用户需要的时间段
        String[] split = timeRange.split(",");
        String page = page1.toString();
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime startTime = LocalDateTime.parse(split[0], df);
        LocalDateTime endTime = LocalDateTime.parse(split[1], df);
        //分页 以及查询条件封装
        if (searchTimeType == 1) {
            Page<BTle> pageInfo = JacksonUtil.parseObject(page, Page.class);  //就是要入参到这个方法里面,需要的参数类型就是String
            LambdaQueryWrapper<BTle> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper.eq(BTle::getSatelliteId, satelliteId)
                    .between(BTle::getInsertTime, startTime, endTime);
            queryWrapper.orderByDesc(BTle::getId);
            List<BTle> tles = tleService.listWithTlePaging(pageInfo, queryWrapper);
            return CommonResponse.success(tles);
        } else if (searchTimeType == 2) {
            Page<BTle> pageInfo = JacksonUtil.parseObject(page, Page.class);
            LambdaQueryWrapper<BTle> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper.eq(BTle::getSatelliteId, satelliteId)
                    .between(BTle::getTleTime, startTime, endTime);
            queryWrapper.orderByDesc(BTle::getId);
            List<BTle> tles = tleService.listWithTlePaging(pageInfo, queryWrapper);
            return CommonResponse.success(tles);
        }
        return CommonResponse.error("参数错误");
    }
}
