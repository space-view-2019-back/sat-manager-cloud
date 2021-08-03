package com.ht.cloud.controller;

import cesiumlanguagewriter.CesiumOutputStream;
import cesiumlanguagewriter.CesiumStreamWriter;
import cn.hutool.core.util.ArrayUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BSatelliteOrbital;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.service.IBSatelliteOrbitalService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.czml.writers.billboard.BillboardWriter;
import com.ht.cloud.utils.czml.writers.billboard.DefaultBillboardInfoProvider;
import com.ht.cloud.utils.czml.writers.label.DefaultLabelInfoProvider;
import com.ht.cloud.utils.czml.writers.label.LabelWriter;
import com.ht.cloud.utils.czml.writers.packet.DocumentPacketInfoProvider;
import com.ht.cloud.utils.czml.writers.packet.DocumentPacketWriter;
import com.ht.cloud.utils.czml.writers.packet.SatellitePacketWriter;
import com.ht.cloud.utils.czml.writers.path.SatellitePathWriter;
import com.ht.cloud.utils.czml.writers.path.TlePathInfoProvider;
import com.ht.cloud.utils.czml.writers.position.SatellitePositionWriter;
import com.ht.cloud.utils.czml.writers.position.TlePositionProvider;
import com.ht.cloud.vo.QueryBtleConditionVO;
import gov.sandia.phoenix.elements.tle.TLE;
import gov.sandia.phoenix.propagators.sgp4.WGS84;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import scala.Some;

import java.awt.*;
import java.io.StringWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 两行数相关Controller
 */
@Slf4j
@RestController
@RequestMapping("tle")
public class TleController {

    @Autowired
    IBTleService tleService;

    @Autowired
    IBSatelliteService satelliteService;

    @Autowired
    IBSatelliteOrbitalService satelliteOrbitalService;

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
     * @param satelliteIds 需要查询的卫星ID 集合
     */
    @RequestMapping("/queryListByPaging")
    public CommonResponse<List<BTle>> queryListByPaging(Long [] satelliteIds) {
//        QueryBtleConditionVO query = JacksonUtil.parseObject(queryCondition, QueryBtleConditionVO.class);
//        Page<BTle> page = query.getPage();
//        IPage<BTle> tleList = tleService.listPaging(page, query);
        List<BTle>tleList = new ArrayList<>();
        for (Long satelliteId : satelliteIds) {
            List<BTle> tle = tleService.lambdaQuery().eq(BTle::getSatelliteId,satelliteId).orderByDesc(BTle::getInsertTime).last("limit 1 offset 0").list();
            tleList.addAll(tle);
        }
        tleList.stream().sorted(Comparator.comparing(BTle::getSatelliteId)).collect(Collectors.toList());
        return CommonResponse.success(tleList);
    }

    public static void main(String[] args) {
        QueryBtleConditionVO vo = new QueryBtleConditionVO();
        vo.setSatelliteId(9L);
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        vo.setTleTimeStart(LocalDateTime.parse("2021-06-11 11:02:39",df));
        vo.setTleTimeStart(LocalDateTime.parse("2021-06-22 02:22:23",df));
        Page<BTle> page = new Page<>();
        page.setSize(5);
        page.setCurrent(1);
        vo.setPage(page);
        System.out.println(JacksonUtil.toJsonString(vo));
    }

    /**
     * 根据卫星两行数生成CZML
     */
    @RequestMapping(value = "/getCzmlByCondition")
    public String getCzmlByCondition(Long[] satelliteIds) {
        /* 获取所有卫星的TLE */
        List<BTle> tleList = new ArrayList<>();
        List<BSatellite> satellites = satelliteService.lambdaQuery()
                .in(ArrayUtil.isNotEmpty(satelliteIds), BSatellite::getId, satelliteIds).list();
        satellites.forEach(item -> {
            BTle tle = tleService.getLatestTleBySatelliteId(item.getId());
            tleList.add(tle);
        });

        /* 获得CZML文件 */
        //read file into stream, try-with-resources
        StringWriter stringWriter = new StringWriter();
        CesiumOutputStream cesiumOutputStream = new CesiumOutputStream(stringWriter);
        cesiumOutputStream.setPrettyFormatting(true);
        //writeEndSequence writes a '['
        cesiumOutputStream.writeStartSequence();
        CesiumStreamWriter cesiumStreamWriter = new CesiumStreamWriter();

        //WRITE REQUIRED CZML DOCUMENT PACKET
        DocumentPacketWriter documentPacketWriter = new DocumentPacketWriter();
        documentPacketWriter.setPacketInfoProvider(new DocumentPacketInfoProvider());
        documentPacketWriter.writePacket(cesiumStreamWriter, cesiumOutputStream);

        //generate values for the next 24 hours
        Date startDate = new Date();
        Date endDate = new Date(startDate.getTime() + (1000 * 60 * 60 * 24));

        for (int i = 0, len = tleList.size(); i < len; i++) {
            BTle temp = tleList.get(i);
            String packetId = temp.getName();// 描述
            String name = temp.getName();// 卫星名称
            String tleLine1 = temp.getTleLine1();
            String tleLine2 = temp.getTleLine2();

            TLE tle = new TLE(new Some<>(name), tleLine1, tleLine2, WGS84.getInstance());

            //CONFIGURE AND WRITE SATELLITE PACKET
            //Configure Label Writer
            LabelWriter labelWriter = new LabelWriter();
            DefaultLabelInfoProvider defaultLabelInfoProvider = new DefaultLabelInfoProvider();
            defaultLabelInfoProvider.setFontProperty("16pt Lucida Console");
            defaultLabelInfoProvider.setTextProperty(name);
            labelWriter.setLabelInfoProvider(defaultLabelInfoProvider);

            //Configure Billboard Writer
            BillboardWriter billboardWriter = new BillboardWriter();
            DefaultBillboardInfoProvider defaultBillboardInfoProvider = new DefaultBillboardInfoProvider();

            // 定义卫星的图标
            // if (i > 0) {
            // defaultBillboardInfoProvider.setImageReferenceString("1#billboard.image");
            // }
            billboardWriter.setBillboardInfoProvider(defaultBillboardInfoProvider);

            //Configure Position Writer
            SatellitePositionWriter satellitePositionWriter = new SatellitePositionWriter();
            TlePositionProvider tlePositionProvider = new TlePositionProvider();
            tlePositionProvider.setTle(tle);
            tlePositionProvider.setStartDate(startDate);
            tlePositionProvider.setEndDate(endDate);
            tlePositionProvider.setTimeStep(500);
            satellitePositionWriter.setPositionProvider(tlePositionProvider);

            //Configure Path Writer
            SatellitePathWriter satelliteOrbitWriter = new SatellitePathWriter();
            TlePathInfoProvider tlePathInfoProvider = new TlePathInfoProvider();
            tlePathInfoProvider.setTle(tle);
            tlePathInfoProvider.setStartDate(startDate);
            tlePathInfoProvider.setWidthProperty(1.2);// 设置卫星轨道宽度
            tlePathInfoProvider.setResolutionProperty(120.0);
            // tlePathInfoProvider.setColorProperty(ColorGenerator.getRandomColor());// 设置卫星轨道颜色随机
            tlePathInfoProvider.setColorProperty(Color.MAGENTA);// 设置卫星轨道颜色
            tlePathInfoProvider.setShowProperty(true);
            satelliteOrbitWriter.setPathInfoProvider(tlePathInfoProvider);

            //Write Satellite Packet
            SatellitePacketWriter satellitePacketWriter = new SatellitePacketWriter();
            satellitePacketWriter.setId(packetId);
            satellitePacketWriter.setLabelWriter(labelWriter);
            satellitePacketWriter.setBillboardWriter(billboardWriter);
            satellitePacketWriter.setSatellitePositionWriter(satellitePositionWriter);
            satellitePacketWriter.setSatellitePathWriter(satelliteOrbitWriter);
            satellitePacketWriter.writePacket(cesiumStreamWriter, cesiumOutputStream);
        }
        cesiumOutputStream.writeEndSequence();
        return stringWriter.toString();
    }

    /**
     * 航天器精轨瞬时根数接收接口
     */
    @RequestMapping("/satelliteOribital")
    public CommonResponse satelliteOribital(String satelliteOrbital) {
        BSatelliteOrbital satelliteOrbital1 = JacksonUtil.parseObject(satelliteOrbital, BSatelliteOrbital.class);
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getCatalogNumber, satelliteOrbital1.getSatelliteCatlogNum()).one();
        satelliteOrbital1.setSatelliteId(satellite.getId());
        satelliteOrbitalService.save(satelliteOrbital1);
        return CommonResponse.success();
    }
}