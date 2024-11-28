package com.ht.cloud.spider;

import cn.hutool.core.util.ObjectUtil;
import com.dtflys.forest.exceptions.ForestRuntimeException;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.forest.entity.dto.SpaceTrackLoginDTO;
import com.ht.cloud.forest.impl.TLEClient;
import com.ht.cloud.model.bo.geo.TLE;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.SpringUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: TLE爬取
 * @author: JiachengLai
 * @create: 2022-09-08
 **/
@Slf4j
@Component
@Order()
public class TLESpider implements CommandLineRunner {

    @Override
    public void run(String... args) throws Exception {
        // crawlFromSpaceTrack();
        // crawlFromCelestrak();
    }

    /**
     * 从Space-Track.org爬取卫星的两行元素（TLE）数据。
     * 该方法每小时第23分执行一次，以避免API调用高峰期，从Space-Track.org获取卫星的TLE数据，
     */
    @Scheduled(cron = "0 23 * * * *")
    public void crawlFromSpaceTrack() {
        // 获取存在两行数编号的卫星
        List<BSatellite> satellites = CacheManager.satelliteIdToBSatelliteCache
                .values()
                .stream()
                .filter(e -> StrUtil.isNotEmpty(e.getCatalogNumber()))
                .toList();

        // 开始从Space-Track.org爬取TLE数据
        List<BTle> saveTles = new ArrayList<>(satellites.size() << 1);
        log.info("TLE爬取开始，正在从[space-track]爬取数据...");
        try {
            saveTles.addAll(crawlFromSpaceTrack(satellites));
        } catch (Exception e1) {
            log.error("TLE方案[space-track]爬取失败！", e1);
        }

        // 两行数据入库
        if (CollectionUtil.isNotEmpty(saveTles)) {
            // 仅入库合规的数据
            saveTles = saveTles.stream().filter(BTle::getValid).toList();
            // 数据入库
            SpringUtil.getBean(IBTleService.class).saveBatch(saveTles);
        }
    }

    /**
     * 从Celestrak获取卫星的两行元素（TLE）数据。
     * 该方法每小时整点执行一次，尝试从Celestrak获取卫星的TLE数据。
     */
    @Scheduled(cron = "0 0 * * * *")
    public void crawlFromCelestrak() {
        List<BSatellite> satellites = CacheManager.satelliteIdToBSatelliteCache
                .values()
                .stream()
                .filter(e -> StrUtil.isNotEmpty(e.getCatalogNumber()))
                .toList();

        /* 两行数据爬取,两种方案同时运行，数据互相弥补 */
        List<BTle> saveTles = new ArrayList<>(satellites.size() << 1);
        log.info("TLE爬取开始，正在从[celestrak]爬取数据...");
        /* 获取数据失败 采用备份方案 */
        for (BSatellite satellite : satellites) {
            BTle tle;
            try {
                tle = crawlFromCelestrak(satellite);
                if (ObjectUtil.isNotNull(tle)) {
                    saveTles.add(tle);
                }
            } catch (Exception e2) {
                if (!e2.getMessage().contains("403 - Forbidden: Access is denied.")) {
                    log.error(String.format("TLE方案[celestrak]爬取[%s]失败！", satellite.getCnName()), e2);
                }
            }
        }

        // 两行数据入库
        if (CollectionUtil.isNotEmpty(saveTles)) {
            // 仅入库合规的数据
            saveTles = saveTles.stream().filter(BTle::getValid).toList();
            // 数据入库
            SpringUtil.getBean(IBTleService.class).saveBatch(saveTles);
        }
    }

    /**
     * 从celestrak爬取tle（只能单星爬取）
     */
    public static BTle crawlFromCelestrak(BSatellite satellite) {
        Long satelliteId = satellite.getId();
        String dbCatId = satellite.getCatalogNumber();
        String crawlInfo;
        try {
            crawlInfo = SpringUtil.getBean(TLEClient.class).crawlFromCelestrak(dbCatId);
        } catch (ForestRuntimeException ex) {
            // 忽略连接超时报错
            if (ex.getMessage().contains("Connect timed out")) {
                return null;
            }
            throw ex;
        }

        if ("No GP data found".equals(crawlInfo)) {
            log.error(String.format("卫星[%s]两行编号[%s]错误", satelliteId, dbCatId));
            return null;
        }
        String[] split = crawlInfo.split("\r\n");

        /* 构建BTle对象 */
        String line1 = split[1];
        String line2 = split[2];
        TLE tle = new TLE(line1, line2);
        BTle bTle = new BTle()
                .setSatelliteId(satelliteId)
                .setName(satellite.getCnName())
                .setTleLine1(line1)
                .setTleLine2(line2)
                .setInsertTime(LocalDateTime.now())
                .setTleTime(tle.getTleTime());

        /* 校验TLE是否合规 有时候会出现爬取到错误数据现象 */
        String tleCatId = getCatIdByTleLine1(line1);
        if (!tleCatId.equals(dbCatId)) {
            log.error("从[celestrak]爬取TLE数据catId错误！配置catId：[{}]，实际爬取到catId：[{}]", dbCatId, tleCatId);
            return null;
        }

        /* 检索或更新缓存 */
        BTle searchResult = CacheManager.getOrUpdateTleCache(bTle);
        if (searchResult != null) {
            // log.info("[{}]最新TLE数据从[celestrak]爬取成功，较历史数据无更新，已抛弃！", satellite.getCnName());
            return null;
        }

        log.info("[{}]最新TLE数据从[celestrak]爬取成功！TleTime为[{}]", satellite.getCnName(), bTle.getTleTime());
        return bTle;
    }

    /**
     * 从space-track爬取tle数据（多星批量爬取）
     */
    public static List<BTle> crawlFromSpaceTrack(List<BSatellite> satellites) {
        Map<String, BSatellite> catIdSatellteMap = satellites.stream().collect(Collectors.toMap(BSatellite::getCatalogNumber, e -> e));

        /* 登录以获取Cookie */
        TLEClient tleClient = SpringUtil.getBean(TLEClient.class);
        tleClient.loginSpaceTrack(new SpaceTrackLoginDTO());

        /* 爬取TLE */
        Set<String> catIdList = satellites.stream()
                .map(BSatellite::getCatalogNumber)
                .collect(Collectors.toSet());
        return tleClient.crawlFromSpaceTrack(String.join(",", catIdList))
                .stream()
                .map(tleMap -> {
                    // 获取属性
                    String line1 = tleMap.get("TLE_LINE1");
                    String line2 = tleMap.get("TLE_LINE2");

                    // 获取当前卫星
                    String tleCatId = getCatIdByTleLine1(line1);
                    BSatellite satellite = catIdSatellteMap.get(tleCatId);
                    Long satelliteId = satellite.getId();

                    TLE tle = new TLE(line1, line2);
                    BTle bTle = new BTle()
                            .setSatelliteId(satelliteId)
                            .setName(satellite.getCnName())
                            .setTleLine1(line1)
                            .setTleLine2(line2)
                            .setInsertTime(LocalDateTime.now())
                            .setTleTime(tle.getTleTime());

                    String dbCatId = satellite.getCatalogNumber();
                    if (!tleCatId.equals(dbCatId)) {
                        log.error("从[space-track]爬取TLE数据catId错误！配置catId：[{}]，实际爬取到catId：[{}]", tleCatId, dbCatId);
                        return null;
                    }

                    /* 检索或更新缓存 */
                    BTle searchResult = CacheManager.getOrUpdateTleCache(bTle);
                    if (searchResult != null) {
                        // log.info("[{}]最新TLE数据从[space-track]爬取成功，较历史数据无更新，已抛弃！", satellite.getCnName());
                        return null;
                    }
                    log.info("[{}]最新TLE数据从[space-track]爬取成功！TleTime为[{}]", satelliteId, tle.getTleTime());
                    return bTle;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * 从两行数第一行从获取catId
     */
    public static String getCatIdByTleLine1(String tle) {
        Matcher matcher = RegexUtil.getMatcher("\\s{1}(\\d+)U", tle);
        if (matcher.find()) {
            return matcher.group(1);
        }
        throw new RuntimeException("获取两行数catId失败！");
    }
}
