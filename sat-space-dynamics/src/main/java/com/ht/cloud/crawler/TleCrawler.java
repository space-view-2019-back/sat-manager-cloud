package com.ht.cloud.crawler;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.utils.OrekitUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.SpringUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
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
public class TleCrawler {
    /**
     * 缓存最新获取的两行数数据
     */
    Map<Long, BTle> satIdBTleMap;

    /**
     * 需要爬取的卫星
     */
    List<BSatellite> satellites;

    public TleCrawler() {
        this.satellites = SpringUtil.getBean(IBSatelliteService.class)
                .lambdaQuery()
                .isNotNull(BSatellite::getCatalogNumber)
                .ne(BSatellite::getCatalogNumber, StringUtils.EMPTY)
                .list();

        Map<Long, BTle> satIdBTleMap = new HashMap<>();
        this.satellites.forEach(satellite -> {
            Long satelliteId = satellite.getId();

            List<BTle> latestTles = SpringUtil.getBean(IBTleService.class)
                    .lambdaQuery()
                    .eq(BTle::getSatelliteId, satelliteId)
                    .orderByDesc(BTle::getTleTime)
                    .last("limit 1 offset 0")
                    .list();
            if (CollectionUtil.isEmpty(latestTles)) {
                return;
            }
            satIdBTleMap.put(satelliteId, latestTles.get(0));
        });
        this.satIdBTleMap = satIdBTleMap;
    }

    private SimpleClientHttpRequestFactory getRequestFactory() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(30000);// 设置连接超时
        requestFactory.setReadTimeout(30000); // 设置读取超时
        return requestFactory;
    }

    /**
     * 爬取卫星两行数数据
     */
    public void crawl() {
        /* 两行数据爬取 */
        List<BTle> saveTles = new ArrayList<>();
        try {
            log.info("TLE爬取开始！正在从space-track爬取数据...");
            List<BTle> tles = crawlFromSpaceTrack(satellites);
            saveTles.addAll(tles);
        } catch (Exception e) {
            log.error("TLE爬取失败！采用备份方案，从celestrak爬取数据...", e);
            /* 获取数据失败 采用备份方案 */
            satellites.forEach(satellite -> {
                BTle tle;
                try {
                    tle = crawlFromCelestrak(satellite);
                    if (ObjectUtil.isNotNull(tle)) {
                        saveTles.add(tle);
                    }
                } catch (Exception e2) {
                    log.error(String.format("TLE备份方案爬取[%s]失败！", satellite.getCnName()), e2);
                }
            });
        }
        SpringUtil.getBean(IBTleService.class).saveBatch(saveTles);
    }

    /**
     * 从celestrak爬取tle（只能单星爬取）
     */
    public BTle crawlFromCelestrak(BSatellite satellite) throws Exception {
        String catId = satellite.getCatalogNumber();

        String response = new RestTemplate(getRequestFactory())
                .getForObject("https://celestrak.com/NORAD/elements/gp.php?FORMAT=TLE&CATNR={1}", String.class, catId);
        if ("No GP data found".equals(response)) {
            throw new RuntimeException(String.format("卫星[%s]两行编号[%s]错误", satellite.getId(), catId));
        }
        String[] split = response.split("\r\n");

        /* 构建BTle对象 */
        Long satelliteId = satellite.getId();
        BTle tle = new BTle();
        tle.setName(satellite.getCnName());
        tle.setTleLine1(split[1]);
        tle.setTleLine2(split[2]);
        tle.setInsertTime(LocalDateTime.now());
        tle.setSatelliteId(satelliteId);
        tle.setTleTime(OrekitUtil.getTleTime(split[1], split[2]));

        /* 校验TLE是否合规 有时候会出现爬取到错误数据现象 */
        String tempCatId = getCatIdByTle(split[1]);
        if (!tempCatId.equals(catId)) {
            log.error("从[celestrak]爬取TLE数据catId错误！配置catId：[{}]，实际爬取到catId：[{}]", catId, tempCatId);
            return null;
        }

        if (tle.equals(satIdBTleMap.get(satelliteId))) {
            // log.info("[{}]最新TLE数据从[celestrak]爬取成功，较历史数据无更新，已抛弃！", satellite.getCnName());
            return null;
        }

        satIdBTleMap.put(satelliteId, tle);
        log.info("[{}]最新TLE数据从[celestrak]爬取成功！TleTime为[{}]", satellite.getCnName(), tle.getTleTime());
        return tle;
    }

    /**
     * 从space-track爬取tle数据（多星批量爬取）
     */
    public List<BTle> crawlFromSpaceTrack(List<BSatellite> satellites) throws Exception {
        Map<String, List<BSatellite>> catIdSatellitesMap = satellites.stream()
                .collect(Collectors.groupingBy(BSatellite::getCatalogNumber));

        /* 调用登录API */
        RestTemplate restTemplate = new RestTemplate(getRequestFactory());
        restTemplate.getMessageConverters().add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> postParameters = new LinkedMultiValueMap<>();
        postParameters.add("identity", "is.jiacheng@gmail.com");
        postParameters.add("password", "lai640524640524");
        ResponseEntity<String> loginResp =
                restTemplate.postForEntity("https://www.space-track.org/ajaxauth/login", postParameters, String.class);
        // 拿到登陆ResponseHeader中的cookie
        String loginRespCookie = loginResp.getHeaders().get("Set-Cookie").toString().split(";")[0].substring(1);

        /* 获取对应的TLE数据 */
        // 设置header
        HttpHeaders tleHeaders = new HttpHeaders();
        tleHeaders.add(HttpHeaders.COOKIE, loginRespCookie);
        HttpEntity<String> tleRequestEntity = new HttpEntity<>(tleHeaders);

        restTemplate = new RestTemplate(getRequestFactory());
        List<HttpMessageConverter<?>> messageConverters = new ArrayList<>();
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setSupportedMediaTypes(Collections.singletonList(MediaType.ALL));
        messageConverters.add(converter);
        restTemplate.setMessageConverters(messageConverters);

        // 获取卫星ID
        Set<String> catIdList = satellites.stream()
                .map(BSatellite::getCatalogNumber)
                .collect(Collectors.toSet());
        String catIdArrStr = String.join(",", catIdList);
        ResponseEntity<Object[]> resEntity = restTemplate.exchange(
                "https://www.space-track.org//basicspacedata/query/class/tle_latest/ORDINAL/1/NORAD_CAT_ID/{catIdArrStr}/predicates/OBJECT_NAME,TLE_LINE1,TLE_LINE2/",
                HttpMethod.GET, tleRequestEntity, Object[].class, catIdArrStr);

        /* 调用登出API */
        restTemplate = new RestTemplate(getRequestFactory());
        restTemplate.getMessageConverters().add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
        restTemplate.exchange("https://www.space-track.org/ajaxauth/logout", HttpMethod.GET, tleRequestEntity,
                String.class);

        /* TLE数据处理 */
        List<BTle> tleList = new ArrayList<>();
        for (Object respObj : resEntity.getBody()) {
            LinkedHashMap<String, String> respObjMap = (LinkedHashMap<String, String>) respObj;
            // String name = respObjMap.get("OBJECT_NAME").toString();
            String tleLine1 = respObjMap.get("TLE_LINE1").toString();
            String tleLine2 = respObjMap.get("TLE_LINE2").toString();

            // 获取当前卫星
            String catId = getCatIdByTle(tleLine1);
            catIdSatellitesMap.get(catId).forEach(satellite -> {
                // 构建BTle对象
                Long satelliteId = satellite.getId();
                String satelliteCnName = satellite.getCnName();
                BTle tle = new BTle();
                tle.setName(satelliteCnName);
                tle.setTleLine1(tleLine1);
                tle.setTleLine2(tleLine2);
                tle.setInsertTime(LocalDateTime.now());
                tle.setSatelliteId(satelliteId);
                tle.setTleTime(OrekitUtil.getTleTime(tleLine1, tleLine2));

                if (tle.equals(satIdBTleMap.get(satelliteId))) {
                    // log.info("[{}]最新TLE数据从[space-track]爬取成功，较历史数据无更新，已抛弃！", satelliteCnName);
                } else {
                    tleList.add(tle);
                    satIdBTleMap.put(satelliteId, tle);
                    log.info("[{}]最新TLE数据从[space-track]爬取成功！TleTime为[{}]", satelliteCnName, tle.getTleTime());
                }
            });
        }

        return tleList;
    }

    /**
     * 从两行数第一行从获取catId
     */
    public String getCatIdByTle(String tle) {
        Matcher matcher = RegexUtil.getMatcher("\\s{1}(\\d+)U", tle);
        if (matcher.find()) {
            return matcher.group(1);
        }
        throw new RuntimeException("获取两行数catId失败！");
    }
}
