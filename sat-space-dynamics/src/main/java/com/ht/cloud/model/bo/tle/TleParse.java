package com.ht.cloud.model.bo.tle;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BSatelliteDegConfig;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.entity.BTleParseResult;
import com.ht.cloud.service.IBSatelliteDegConfigService;
import com.ht.cloud.service.IBTleParseResultService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.SpringUtil;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import com.ht.cloud.utils.orbit.OrbitUtil;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.util.FastMath;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.TimeZone;

@Slf4j
@NoArgsConstructor
public class TleParse {

    private BTle bTle;
    private BSatellite satellite;
    private LocalDateTime startTime;
    private LocalDateTime nowTime;


    public TleParse(BTle bTle, BSatellite satellite) {
        this.bTle = bTle;
        this.satellite = satellite;
        this.nowTime = LocalDateTime.now();

    }

    public TleParse(BTle bTle, BSatellite satellite,LocalDateTime startTime) {
        this(bTle,satellite);
        this.startTime = startTime;
    }
    public void parse() {
        try{
            startParse();
        }catch (Exception e){
            log.error("TLE解析失败  ",e);
        }
    }

    public void startParse() {

        TLE tle = new TLE (bTle.getTleLine1(), bTle.getTleLine2());
        if(ObjectUtil.isNull(startTime)){
            //如果没有设置时间，统一往后推一个小时
            startTime = LocalDateTimeUtil.parse(LocalDateTimeUtil.format(bTle.getTleTime(),"yyyy-MM-dd HH"),"yyyy-MM-dd HH").plusHours(1);
        }
        IBSatelliteDegConfigService satelliteDegConfigService = SpringUtil.getBean(IBSatelliteDegConfigService.class);
        IBTleParseResultService tleParseResultService = SpringUtil.getBean(IBTleParseResultService.class);
        //清除掉TLE之后的解析数据，保留最新的TLE解析数据
        tleParseResultService.lambdaUpdate().eq(BTleParseResult::getSatelliteId,satellite.getId()).ge(BTleParseResult::getEpochTime,startTime).remove();
        log.info("{} 数据清除 {}",satellite.getCnName(),startTime);
        //获取外推时长限制，每小时生成一次报告
        int tleExtHours = Integer.parseInt(SpringUtil.getBean(IDEnumerateService.class).getValue("TLE_EXT_HOURS"));

        //找到基础配置
        List<BSatelliteDegConfig> satelliteDegConfigs = satelliteDegConfigService.getEnableCfgList();
        Map<Long,BSatelliteDegConfig> satelliteDegConfigServiceMap = satelliteDegConfigs.stream().collect(Collectors.toMap(BSatelliteDegConfig::getSatelliteId, Function.identity()));

        BSatelliteDegConfig satelliteDegConfig = satelliteDegConfigServiceMap.get(satellite.getId());

        List<BTleParseResult> virtualTleParseResultList = new ArrayList<>();
        List<BTleParseResult> tleParseResultList = new ArrayList<>();

        BTleParseResult  tlePars = new BTleParseResult(satellite.getId(), bTle);
        tlePars.setTleParse(Boolean.TRUE);
        tlePars.setEpochTime(AbsoluteDateUtil.toUTC8LocaldateTime(tle.getDate()));
        tlePars.setEccentricity(tle.getE());
        tlePars.setRaan(OrbitUtil.normalDeg(FastMath.toDegrees(tle.getRaan())));
        tlePars.setInclination(OrbitUtil.normalDeg(FastMath.toDegrees(tle.getI())));
        tlePars.setArgOfPerigee(OrbitUtil.normalDeg(FastMath.toDegrees(tle.getPerigeeArgument())));
        tlePars.setSemiMajorAxis(tle.computeSemiMajorAxis()/1000.0);

        tleParseResultList.add(tlePars);
        for (int hourIdx = 0; hourIdx < tleExtHours; hourIdx++) {
            BTleParseResult  tleParseResult = new BTleParseResult(satellite.getId(), bTle);
            LocalDateTime calcTime = startTime.plusHours(hourIdx);
            log.info("{}开始计算外推时长{}",satellite.getCnName(),calcTime);
            tleParseResult.setEpochTime(calcTime);
            // 将目标时间转换为UTC时间（北京时间减8小时）
            AbsoluteDate targetDate = AbsoluteDateUtil.utc8ToAbsoluteDate(calcTime);
            // 计算外推时长并更新轨道参数
            double extrapolationHours  =  targetDate.durationFrom(tle.getDate()) / 3600.0;;
            log.info("卫星 {} 的外推时长: {} 小时", satellite.getCnName(), extrapolationHours);
            tleParseResult.setExtHours(extrapolationHours);
            try{
                calcOrbitParams(tleParseResult,tle,targetDate);
            }catch (Exception e){
                log.error("更新卫星 {} 的轨道参数时发生错误:", satellite.getCnName(), e);
                continue;
            }
            tleParseResultList.add(tleParseResult);
            if(ObjectUtil.isNotNull(satelliteDegConfig.getRefSatelliteId())){
                //计算构型参数
                tleParseResult.setRefDegConfigId(satelliteDegConfig.getId());
                //如果被认为基准星，更新关联的其他解析，判断构型
                if(satelliteDegConfig.getRefSatelliteId().equals(satellite.getId())){
                    List<Long> satelliteDegCfgs =  satelliteDegConfigs.stream().filter(item->satelliteDegConfig.getRefSatelliteId().equals(item.getRefSatelliteId())
                            && !item.getId().equals(satelliteDegConfig.getId())).map(BSatelliteDegConfig::getSatelliteId).toList();
                    List<BTleParseResult> refTleParseResult = tleParseResultService.lambdaQuery().in(BTleParseResult::getSatelliteId,satelliteDegCfgs)
                            .eq(BTleParseResult::getEpochTime,calcTime).list();
                    if(CollectionUtil.isNotEmpty(refTleParseResult)){
                        refTleParseResult.forEach(itemResult->{
                            BSatelliteDegConfig itemCfg =  satelliteDegConfigServiceMap.get(itemResult.getSatelliteId());
                            //求与基准星相位差
                            itemResult.calcRelativePhase(tleParseResult,itemCfg);
                            //求与基准星RAAN差
                            itemResult.calRelativeRAAN(tleParseResult,itemCfg);
                            itemResult.calcOutOfBounds(itemCfg);
                            virtualTleParseResultList.add(itemResult );
                        }) ;
                    }
                }else {
                    //找同一时刻基准星的解析结果
                    BTleParseResult refResult =  tleParseResultService.lambdaQuery()
                            .eq(BTleParseResult::getSatelliteId,satelliteDegConfig.getRefSatelliteId())
                            .eq(BTleParseResult::getEpochTime,calcTime).one();

                    if(ObjectUtil.isNull(refResult)){
                        log.error("基准星{}未更新TLE", satellite.getCnName());
                        continue;
                    }
                    //求与基准星相位差
                    tleParseResult.calcRelativePhase(refResult,satelliteDegConfig);
                    //求与基准星RAAN差
                    tleParseResult.calRelativeRAAN(refResult,satelliteDegConfig);
                    tleParseResult.calcOutOfBounds(satelliteDegConfig);
                }
                //需要进行构型计算
                if(ObjectUtil.isNotNull(satelliteDegConfig.getVirtualRefSatelliteId())){
                    //2.增加虚拟基准星计算
                    //这里要找到所有虚拟卫星ID一致的(不包含当前卫星),可能库里面并灭有数据
                    // List<Long> satelliteDegCfgs =  satelliteDegConfigs.stream().filter(item->satelliteDegConfig.getVirtualRefSatelliteId().equals(item.getVirtualRefSatelliteId())
                    //         && !item.getId().equals(satelliteDegConfig.getId())).map(BSatelliteDegConfig::getId).toList();
                    // if(CollectionUtil.isNotEmpty(satelliteDegCfgs)){
                    //     List<BTleParseResult> lastVirtualTleParseResult = tleParseResultService.lambdaQuery().eq(BTleParseResult::getSatelliteId,satellite.getId()).eq(BTleParseResult::getEpochTime,calcTime).in(BTleParseResult::getRefDegConfigId,satelliteDegCfgs).list();
                    //     virtualTleParseResultList.addAll(lastVirtualTleParseResult);
                    //     AtomicDouble defDegAtom = new AtomicDouble(tleParseResult.getRelativePhase()),defRaanDegAtom = new AtomicDouble(tleParseResult.getRelativeRaan());
                    //     virtualTleParseResultList.forEach(curResult->{
                    //         BSatelliteDegConfig curDegConfig = satelliteDegConfigServiceMap.get(curResult.getSatelliteId());
                    //         //求虚拟基准星与基准星相位差
                    //         curResult.calcRelativePhase(curDegConfig);
                    //         //求虚拟基准星与基准星RAAN差
                    //         curResult.calRelativeRAAN(curDegConfig);
                    //         defDegAtom.addAndGet(curResult.getRelativePhase());
                    //         defRaanDegAtom.addAndGet(curResult.getRelativeRaan());
                    //         curResult.setUpdateAt(nowTime);
                    //     });
                    //     //求平均差
                    //     double  avgDeg = defDegAtom.get() / virtualTleParseResultList.size(),avgRaanDeg = defRaanDegAtom.get() / virtualTleParseResultList.size();
                    //     virtualTleParseResultList.forEach(curResult->{
                    //         curResult.setRelativePhase(curResult.getRelativePhase()- avgDeg);
                    //         curResult.setRelativeRaan(curResult.getRelativeRaan() -avgRaanDeg);
                    //         BSatelliteDegConfig curDegConfig = satelliteDegConfigServiceMap.get(curResult.getSatelliteId());
                    //         //3.卫星漂移判定
                    //         curResult.calcOutOfBounds(curDegConfig);
                    //     });
                    // }
                }
            }
        }

        //找到需要更新的和添加的
        virtualTleParseResultList.removeIf(item->item.getSatelliteId().equals(satellite.getId()));
        if(CollectionUtil.isNotEmpty(virtualTleParseResultList)){
            tleParseResultService.updateRelativeInfo(virtualTleParseResultList);
        }
        tleParseResultService.saveBatch(tleParseResultList);
        satelliteDegConfigService.lambdaUpdate().eq(BSatelliteDegConfig::getId,satelliteDegConfig.getId()).set(BSatelliteDegConfig::getLastParseId,tleParseResultList.get(tleParseResultList.size()-1).getId()).update();
    }
    /**
     * 使用外推时长更新卫星轨道参数
     */
    private void calcOrbitParams(BTleParseResult  tleParseResult,TLE tle,AbsoluteDate targetDate) {
        TLEPropagator propagator = TLEPropagator.selectExtrapolator(tle);
        // 计算外推后的时间点转换为开普勒轨道要素
        KeplerianOrbit orbit = OrbitUtil.getKeplerianOrbit(propagator,targetDate);

        // 更新卫星参数
        tleParseResult.setSemiMajorAxis(orbit.getA() / 1000.0); // 转换为km

        tleParseResult.setEccentricity(orbit.getE());
        tleParseResult.setInclination(OrbitUtil.normalDeg(FastMath.toDegrees(orbit.getI())));
        double raan = OrbitUtil.normalDeg(FastMath.toDegrees(orbit.getRightAscensionOfAscendingNode()));
        tleParseResult.setRaan(raan);
        tleParseResult.setArgOfPerigee(OrbitUtil.normalDeg(FastMath.toDegrees(orbit.getPerigeeArgument())));
        tleParseResult.setMeanAnomaly(OrbitUtil.normalDeg(FastMath.toDegrees(orbit.getMeanAnomaly())));

        // 计算降交点地方时
        tleParseResult.setLocalTimeDn(calculateLocalTimeDN(raan, targetDate));

        // 计算远地点时刻
        calculateApogeeTime(tleParseResult, orbit, targetDate);

        // 计算近地点和远地点高度
        tleParseResult.setPerigeeHeight(tleParseResult.getSemiMajorAxis() * (1.0 - tleParseResult.getEccentricity()) - OrbitUtil.RE);
        tleParseResult.setApogeeHeight(tleParseResult.getSemiMajorAxis() * (1.0 + tleParseResult.getEccentricity()) -OrbitUtil.RE);

        // 更新交点周期
        double mu = Constants.WGS84_EARTH_MU / 1e9; // 转换为km^3/s^2
        tleParseResult.setNodalPeriod(2.0 * Math.PI * Math.sqrt(Math.pow(tleParseResult.getSemiMajorAxis(), 3) / mu));

        // 计算漂移率
        calculateDriftRates(tleParseResult);
        // 计算纬度辐角
        double argOfLatitude = FastMath.toDegrees(orbit.getTrueAnomaly() + orbit.getPerigeeArgument());
        tleParseResult.setArgOfLatitude(OrbitUtil.normalDeg(argOfLatitude));
    }

    /**
     * 计算降交点地方时
     * @param raan 升交点赤经（度）
     * @param date 计算时间
     * @return 降交点地方时（格式：HH:mm:ss）
     */
    private String calculateLocalTimeDN(double raan, AbsoluteDate date) {
        try {
            // 计算儒略世纪数
            double jcentury = date.durationFrom(AbsoluteDate.J2000_EPOCH) / (36525.0 * 86400.0);
            
            // 计算太阳平近点角
            double M = 357.52911 + 35999.05029 * jcentury - 0.0001537 * jcentury * jcentury;
            M = OrbitUtil.normalDeg(M);
            
            // 计算太阳平黄经
            double L0 = 280.46646 + 36000.76983 * jcentury + 0.0003032 * jcentury * jcentury;
            L0 = OrbitUtil.normalDeg(L0);
            
            // 计算太阳中心差
            double C = (1.914602 - 0.004817 * jcentury - 0.000014 * jcentury * jcentury) * Math.sin(Math.toRadians(M))
                    + (0.019993 - 0.000101 * jcentury) * Math.sin(Math.toRadians(2 * M))
                    + 0.000289 * Math.sin(Math.toRadians(3 * M));
            
            // 计算太阳真黄经
            double trueLongitude = L0 + C;
            
            // 计算黄赤交角
            double epsilon = 23.439 - 0.00000036 * jcentury;
            
            // 计算太阳赤经
            double alpha = Math.atan2(Math.cos(Math.toRadians(epsilon)) * Math.sin(Math.toRadians(trueLongitude)),
                    Math.cos(Math.toRadians(trueLongitude)));
            alpha = FastMath.toDegrees(alpha);
            if (alpha < 0) {
                alpha += 360;
            }
            
            // 计算降交点赤经（升交点赤经 + 180度）
            double dnRaan = OrbitUtil.normalDeg(raan + 180.0);
            
            // 计算地方时角（度）
            double localHourAngle = dnRaan - alpha;
            localHourAngle = OrbitUtil.normalDeg(localHourAngle);
            
            // 转换为小时
            double localTime = localHourAngle / 15.0;  // 15度/小时
            if (localTime < 0) {
                localTime += 24.0;
            }
            
            // 转换为HH:mm:ss格式
            int hours = (int) localTime;
            double minutes = (localTime - hours) * 60;
            int mins = (int) minutes;
            int seconds = (int) ((minutes - mins) * 60);
            
            return String.format("%02d:%02d:%02d", hours, mins, seconds);
        } catch (Exception e) {
            log.error("计算降交点地方时时发生错误: {}", e.getMessage());
            return "00:00:00";
        }
    }

    /**
     * 计算远地点时刻
     * 考虑J2摄动影响的远地点时刻计算
     */
    private void calculateApogeeTime(BTleParseResult tleParseResult, KeplerianOrbit orbit, AbsoluteDate currentDate) {
        try {
            // 获取轨道周期
            double period = orbit.getKeplerianPeriod();
            
            // 计算J2摄动引起的轨道周期变化
            double a = orbit.getA();
            double i = orbit.getI();
            double e = orbit.getE();
            
            // J2项引起的轨道周期变化
            double j2PeriodChange = -1.5 * OrbitUtil.J2 * Math.pow(OrbitUtil.RE / a, 2) * period 
                    * (1.0 - 1.5 * Math.pow(Math.sin(i), 2)) 
                    * (1.0 - e * e) * Math.sqrt(1.0 - e * e);
            
            // 考虑J2摄动的实际轨道周期
            double actualPeriod = period + j2PeriodChange;
            
            // 计算当前时刻到远地点的时间
            double meanAnomaly = orbit.getMeanAnomaly();
            double timeToApogee;
            
            if (meanAnomaly < Math.PI) {
                // 如果当前在近地点到远地点之间
                timeToApogee = actualPeriod * (Math.PI - meanAnomaly) / (2.0 * Math.PI);
            } else {
                // 如果当前在远地点到近地点之间
                timeToApogee = actualPeriod * (3.0 * Math.PI - meanAnomaly) / (2.0 * Math.PI);
            }
            
            // 计算远地点时刻
            AbsoluteDate apogeeDate = currentDate.shiftedBy(timeToApogee);
            
            // 转换为北京时间
            tleParseResult.setApogeeTime(AbsoluteDateUtil.toUTC8LocaldateTime(apogeeDate));
            
            // 记录计算参数，用于调试
            log.debug("卫星{}远地点时刻计算参数: 轨道周期={}s, J2周期变化={}s, 实际周期={}s, 到远地点时间={}s", 
                    satellite.getCnName(), period, j2PeriodChange, actualPeriod, timeToApogee);
                    
        } catch (Exception e) {
            log.error("计算卫星{}的远地点时刻时发生错误: {}", satellite.getCnName(), e.getMessage());
            // 设置当前时间作为默认值
            tleParseResult.setApogeeTime(AbsoluteDateUtil.toUTC8LocaldateTime(currentDate));
        }
    }

    /**
     * 计算漂移率
     */
    private void calculateDriftRates(BTleParseResult  tleParseResult) {
        // 计算RAAN漂移率
        tleParseResult.setRaanDriftRate(-9.964 * Math.pow(OrbitUtil.RE / tleParseResult.getSemiMajorAxis(), 3.5)
                * Math.cos(Math.toRadians(tleParseResult.getInclination())));

        //轨道周期
        double orbitalPeriod = 2 * Math.PI * Math.sqrt(
                Math.pow(tleParseResult.getSemiMajorAxis(), 3) / OrbitUtil.MIUE
        );
        // 计算纬度辐角漂移率
        double nodalPeriod = orbitalPeriod * (
                1 - 1.5 * OrbitUtil.J2 * Math.pow(OrbitUtil.RE / tleParseResult.getSemiMajorAxis(), 2)
                        * (3 - 4 * Math.sin(tleParseResult.getInclination())* Math.sin(tleParseResult.getInclination()))
        );

        tleParseResult.setArgLatDriftRate(OrbitUtil.normalDeg(nodalPeriod));
    }

}
