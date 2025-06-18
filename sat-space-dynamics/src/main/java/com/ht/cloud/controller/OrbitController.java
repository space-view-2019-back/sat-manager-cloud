package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.SatelliteExcelDegConfig;
import com.ht.cloud.model.bo.tle.TleParse;
import com.ht.cloud.model.dto.QuerySateFormationDto;
import com.ht.cloud.model.dto.orbit.QueryMeanOrbitDTO;
import com.ht.cloud.model.dto.orbit.QueryMeanOrbitElementDTO;
import com.ht.cloud.model.dto.orbit.QuerySignSatMeanOrbitDTO;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BSatelliteDegConfig;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.entity.BTleParseResult;
import com.ht.cloud.model.vo.SateFormationVo;
import com.ht.cloud.model.vo.orbit.MeanOrbitElementVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.QxExcelUtils;
import com.ht.cloud.utils.SpringUtil;
import com.ht.cloud.utils.orbit.OrbitUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-07-23
 **/

@Slf4j
@RestController
@RequestMapping("/orbit")
public class OrbitController {

    @Autowired
    private IBTleService tleService;


    @Autowired
    private IBProviderServiceNotifyService notifyService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBSatelliteDegConfigService satelliteDegConfigService;

    @Autowired
    private IBTleParseResultService tleParseResultService;

    @RequestMapping("/tleToOrbit")
    public CommonResponse<?> tleToOrbit(@RequestBody BTle tle) {
        return null;
    }

    @RequestMapping("/sateFormation")
    public CommonResponse<SateFormationVo> sateFormation(@RequestBody @Valid QuerySateFormationDto sateFormationDto) {
        return CommonResponse.success(tleService.sateFormation(sateFormationDto));
    }


    @RequestMapping("/sateFormationTest")
    public CommonResponse<SateFormationVo> sateFormationTest(@RequestBody @Valid QuerySateFormationDto sateFormationDto) {
        notifyService.pushSatelliteFormation(tleService.sateFormation(sateFormationDto));
        return CommonResponse.success(null);
    }

    /**
     * 获取某时刻的平根轨道列表
     * @return
     */
    @RequestMapping("/meanOrbitList")
    public CommonResponse<?> meanOrbitList(@RequestBody @Valid QueryMeanOrbitDTO queryMeanOrbitDTO) {

       List<BTleParseResult> tleParseResultList = tleParseResultService.lambdaQuery()
                .between(BTleParseResult::getEpochTime,queryMeanOrbitDTO.getStartTime(),queryMeanOrbitDTO.getEndTime())
                .in(BTleParseResult::getSatelliteId,queryMeanOrbitDTO.getSatelliteIds()).orderByDesc(BTleParseResult::getSatelliteId)
                .eq(BTleParseResult::getTleParse,Boolean.FALSE)
                .orderByDesc(BTleParseResult::getEpochTime).list();
        tleParseResultList.forEach(item->{
            item.setSatelliteName(CacheManager.satelliteIdToBSatelliteCache.get(item.getSatelliteId()).getCnName());
        });
        return CommonResponse.success(tleParseResultList);
    }

    /**
     * 获取某时刻的平根轨道图表
     * @return
     */
    @RequestMapping("/meanOrbitChart")
    public CommonResponse<?> meanOrbitChart(@RequestBody @Valid QuerySignSatMeanOrbitDTO queryMeanOrbitDTO) {

        List<BTleParseResult> tleParseResultList = tleParseResultService.lambdaQuery()
                .eq(BTleParseResult::getSatelliteId,queryMeanOrbitDTO.getSatelliteId())
                .between(BTleParseResult::getEpochTime,queryMeanOrbitDTO.getStartTime(),queryMeanOrbitDTO.getEndTime())
                .eq(BTleParseResult::getTleParse,Boolean.FALSE)
                .orderByAsc(BTleParseResult::getEpochTime).list();

        Map<String, List<List<Object>>> chartData = new HashMap<>();

        if (tleParseResultList != null && !tleParseResultList.isEmpty()) {
            // Collections.reverse(tleParseResultList);
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            List<List<Object>> raanDataPoints = new ArrayList<>();
            List<List<Object>> inclinationDataPoints = new ArrayList<>();
            List<List<Object>> argOfPerigeeDataPoints = new ArrayList<>();
            List<List<Object>> smaDataPoints = new ArrayList<>();
            List<List<Object>> eccentricityDataPoints = new ArrayList<>();

            for (BTleParseResult result : tleParseResultList) {
                String formattedTime = result.getEpochTime().format(formatter);
                raanDataPoints.add(List.of(formattedTime, result.getRaan()));
                inclinationDataPoints.add(List.of(formattedTime, result.getInclination()));
                argOfPerigeeDataPoints.add(List.of(formattedTime, result.getArgOfPerigee()));
                smaDataPoints.add(List.of(formattedTime, result.getSemiMajorAxis()));
                eccentricityDataPoints.add(List.of(formattedTime, result.getEccentricity()));
            }

            chartData.put("raan", raanDataPoints);
            chartData.put("inclination", inclinationDataPoints);
            chartData.put("argOfPerigee", argOfPerigeeDataPoints);
            chartData.put("sma", smaDataPoints);
            chartData.put("eccentricity", eccentricityDataPoints);
        }
        return CommonResponse.success(chartData);
    }


    @RequestMapping("/lastMeanOrbit")
    public CommonResponse<?> lastMeanOrbit(@RequestBody @Valid QueryMeanOrbitElementDTO queryMeanOrbitElementDTO) {
        Long lastParseId = satelliteDegConfigService.lambdaQuery().eq(BSatelliteDegConfig::getSatelliteId,queryMeanOrbitElementDTO.getSatelliteIds().get(0))
                .last(SystemGlobalConstant.LAST_ONE).one().getLastParseId();

        BTleParseResult parseResult =  tleParseResultService.getById(lastParseId);
        parseResult.setSma(parseResult.getSemiMajorAxis()- OrbitUtil.RE);
        return  CommonResponse.success(parseResult);
    }

    @RequestMapping("/meanOrbitElementChart")
    public CommonResponse<?> meanOrbitElementChart(@RequestBody @Valid QueryMeanOrbitElementDTO queryMeanOrbitElementDTO) {
        List<BTleParseResult> tleParseResultList = tleParseResultService.findLatestParseResult(queryMeanOrbitElementDTO);
        Map<Integer, List<MeanOrbitElementVO>> chartData = new HashMap<>();
        //对应A-C E-G
        for (int idx = 1; idx <8; idx++) {
            chartData.put(idx,new ArrayList<>());
        }
        if (CollectionUtil.isNotEmpty(tleParseResultList)) {
            tleParseResultList.forEach(item->{
                String sat = CacheManager.satelliteIdToBSatelliteCache.get(item.getSatelliteId()).getCnName();
                chartData.get(1).add(new MeanOrbitElementVO(sat,item.getSemiMajorAxis(),item.getArgOfLatitude()));
                chartData.get(2).add(new MeanOrbitElementVO(sat,item.getSemiMajorAxis()- OrbitUtil.RE));
                chartData.get(3).add(new MeanOrbitElementVO(sat,item.getArgOfPerigee()));
                chartData.get(4).add(new MeanOrbitElementVO(sat,item.getRelativeRaan(),item.getRelativeRaanRate()));
                chartData.get(5).add(new MeanOrbitElementVO(sat,item.getRelativeArgLat(),item.getRelativeArgLatRate()));
                //找出10天前最近一条
                BTleParseResult day10Ret = tleParseResultService.lambdaQuery().eq(BTleParseResult::getSatelliteId,item.getSatelliteId()).le(BTleParseResult::getEpochTime,item.getEpochTime().minusDays(10))
                                .orderByDesc(BTleParseResult::getEpochTime).last(SystemGlobalConstant.LAST_ONE).one();
                double calcBet =  0.0;
                if(ObjectUtil.isNotNull(day10Ret)){
                    calcBet = Integer.parseInt(item.getLocalTimeDn().replaceAll(":",""))-Integer.parseInt(day10Ret.getLocalTimeDn().replaceAll(":",""));
                }
                chartData.get(6).add(new MeanOrbitElementVO(sat,item.getLocalTimeDn(),calcBet));
                chartData.get(7).add(new MeanOrbitElementVO(sat, LocalDateTimeUtil.format(item.getEpochTime(),"MM-dd HH:mm")));
            });
        }
        chartData.forEach((key,val)->{
            val.sort(Comparator.comparing(MeanOrbitElementVO::getSat));
        });
        return CommonResponse.success(chartData);
    }

    @RequestMapping("/test")
    public CommonResponse<?> test(@RequestParam("file") MultipartFile file) {
        try (InputStream inputStream = file.getInputStream(); // 自动关闭流
            ExcelReader reader = ExcelUtil.getReader(inputStream)) { // 使用try-with-resources
            List<SatelliteExcelDegConfig> dataList = QxExcelUtils.readerSheetData(
                    reader, "b_satellite",  // 实际sheet名称
                    SatelliteExcelDegConfig.class
            );
            Map<String, BSatellite> satelliteMap =  satelliteService.lambdaQuery().isNotNull(BSatellite::getCatalogNumber).list().stream().collect(Collectors.toMap(BSatellite::getCatalogNumber, Function.identity(),(e1,e2) -> e1));
            dataList.removeIf(item-> !satelliteMap.containsKey(item.getSatelliteTleNumber()));

            Map<String, String> satelliteCodeMap =  dataList.stream().collect(Collectors.toMap(SatelliteExcelDegConfig::getSatelliteCode, SatelliteExcelDegConfig::getSatelliteTleNumber,(e1,e2) -> e1));

            satelliteDegConfigService.saveBatch(
                dataList.stream().map(item->
                        {
                            BSatelliteDegConfig satelliteDegConfig =   item.transEty(satelliteMap.get(item.getSatelliteTleNumber()),satelliteMap.get(satelliteCodeMap.get(item.getRefSatelliteCode())));
                            if( "1".equals(item.getRefVir())){
                                satelliteDegConfig.setVirtualRefSatelliteId(satelliteDegConfig.getRefSatelliteId());
                            }
                            return satelliteDegConfig;
                        }
                ).toList()
            );
        } catch (IOException e) {
            log.error("文件读取失败", e);
            return CommonResponse.error("文件读取失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("数据处理异常", e);
            return CommonResponse.error("数据处理失败：" + e.getMessage());
        }
        return CommonResponse.success();
    }

    @RequestMapping("/test2")
    public CommonResponse<?> test2() {
        List<BSatelliteDegConfig> satelliteDegConfigs = SpringUtil.getBean(IBSatelliteDegConfigService.class).list();
        // 2. 为每个卫星ID查询其最新的TLE记录
        for (BSatelliteDegConfig degConfig : satelliteDegConfigs) {
            BTle tle = SpringUtil.getBean(IBTleService.class).lambdaQuery()
                    .eq(BTle::getSatelliteId, degConfig.getSatelliteId())
                    .orderByDesc(BTle::getInsertTime)
                    .last(SystemGlobalConstant.LAST_ONE) // 获取排序后的第一条，即最新的
                    .one();
            new TleParse(tle,CacheManager.getSatellite(tle.getSatelliteId())).parse();
        }
        return CommonResponse.success();
    }

}
