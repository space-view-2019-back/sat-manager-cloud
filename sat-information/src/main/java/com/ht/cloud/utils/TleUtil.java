package com.ht.cloud.utils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.TimeScalesFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description: TLE 工具类
 * @author: JiachengLai
 * @create: 2020-11-26
 **/
@Slf4j
public class TleUtil {

    public static BTle getTLEByCatId(String catId) throws Exception {
        String response = new RestTemplate(getRequestFactory())
                .getForObject("https://celestrak.com/NORAD/elements/gp.php?FORMAT=TLE&CATNR={1}", String.class, catId);
        String[] split = response.split("\r\n");

        /* 获取catId所对应卫星id */
        BSatellite satellite = ServiceUtil.util.satelliteService.lambdaQuery()
                .select(BSatellite::getId, BSatellite::getCnName).eq(BSatellite::getCatalogNumber, catId).one();

        /* 填充BTle对象 */
        BTle tle = new BTle();
        tle.setName(satellite.getCnName());
        tle.setTleLine1(split[1]);
        tle.setTleLine2(split[2]);
        tle.setInsertTime(LocalDateTime.now());
        tle.setSatelliteId(satellite.getId());
        Date date = new TLE(split[1], split[2]).getDate().toDate(TimeScalesFactory.getUTC());
        tle.setTleTime(DateUtil.toLocalDateTime(date));

        /* 校验TLE是否合规 有时候会出现爬取到错误数据现象 */
        String tempCatId = getCatIdByTle(split[1]);
        if (!tempCatId.equals(catId)) {
            throw new RuntimeException("TLE数据catId错误！配置catId"+catId+"实际爬取到catId"+tempCatId);
        }
        return tle;
    }

    private static SimpleClientHttpRequestFactory getRequestFactory() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(30000);// 设置连接超时
        requestFactory.setReadTimeout(30000); // 设置读取超时
        return requestFactory;
    }


    public static List<BTle> getTLEByCatIds(List<String> catIdList) throws Exception {
        /* 抓包用配置 */
        // System.setProperty("http.proxyHost", "127.0.0.1");
        // System.setProperty("https.proxyHost", "127.0.0.1");
        // System.setProperty("http.proxyPort", "8888");
        // System.setProperty("https.proxyPort", "8888");
        /* 调用登录API */
        RestTemplate restTemplate = new RestTemplate(getRequestFactory());
        restTemplate.getMessageConverters().add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> postParameters = new LinkedMultiValueMap<String, String>();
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
            LinkedHashMap respObjMap = (LinkedHashMap) respObj;
            // String name = respObjMap.get("OBJECT_NAME").toString();
            String tleLine1 = respObjMap.get("TLE_LINE1").toString();
            String tleLine2 = respObjMap.get("TLE_LINE2").toString();

            BTle tle = new BTle();
            tle.setTleLine1(tleLine1);
            tle.setTleLine2(tleLine2);
            tle.setInsertTime(LocalDateTime.now());
            BSatellite satellite = TleUtil.getSatelliteByTle(tleLine1);
            tle.setName(satellite.getCnName());
            tle.setSatelliteId(satellite.getId());
            Date date = new TLE(tleLine1, tleLine2).getDate().toDate(TimeScalesFactory.getUTC());
            tle.setTleTime(DateUtil.toLocalDateTime(date));
            tleList.add(tle);
            log.info("【卫星{}】 最新TLE数据爬取成功！",satellite.getCnName());
        }

        return tleList;
    }

    public static void getLatestTleData() {
        List<BSatellite> satelliteList =
                ServiceUtil.util.satelliteService.lambdaQuery().ge(BSatellite::getCatalogNumber, StringUtils.EMPTY).list();
        List<String> catList = satelliteList.stream().map(BSatellite::getCatalogNumber).collect(Collectors.toList());
        /* 通过space-track批量获取TLE数据 */
        try {
            List<BTle> tleList = TleUtil.getTLEByCatIds(catList);
            // 数据入库
            ServiceUtil.util.tleService.saveBatch(tleList);
            // tle数据进缓存
            tleList.forEach(item -> {
                ServiceUtil.util.redisService.set(
                        String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BTLE_ID, item.getSatelliteId()),
                        JacksonUtil.toJsonString(item));
            });
            // 推送至日志MQ
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_TLE_GAIN,
                    JacksonUtil.toJsonString(tleList), null, null);
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        } catch (Exception e) {
            log.error(e.getMessage(),e);
            log.error("获取数据失败 采用备份方案");
            /* 获取数据失败 采用备份方案 */
            satelliteList.forEach(item -> {
                BTle tle = null;
                try {
                    tle = TleUtil.getTLEByCatId(item.getCatalogNumber());
                    ServiceUtil.util.tleService.save(tle);
                    ServiceUtil.util.redisService.set(
                            String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BTLE_ID, item.getId()),
                            JacksonUtil.toJsonString(tle));
                    // 推送至日志MQ
                    SServiceLog log =
                            ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_TLE_GAIN, tle, null, item.getId());
                    ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
                } catch (Exception e2) {
                    log.error("备份方案失败..{}", e2.getMessage());
                }
            });
        }
    }

    public static String getCatIdByTle(String tle) {
        Matcher matcher = RegexUtil.getMatcher("\\s{1}(\\d+)U", tle);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }

    public static BSatellite getSatelliteByTle(String tle) {
        String cadId = TleUtil.getCatIdByTle(tle);
        return ServiceUtil.util.satelliteService.lambdaQuery().eq(BSatellite::getCatalogNumber, cadId).one();
    }

}
