package com.ht.cloud.lifeCycle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
import com.ht.cloud.bo.ClientData;
import com.ht.cloud.bo.Detail;
import com.ht.cloud.bo.ResponseInfoBO;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRStationDetailService;
import com.ht.cloud.utils.HttpClientUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.NumberUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRStationDetailService stationDetailService;

    @Override
    public void run(ApplicationArguments args) {
        //开启新线程更新地面站信息
//        new Thread(() -> {
//            this.updateStationRealTimeInfo();
//        }).start();
    }

    private void updateStationRealTimeInfo() {
//        for (; ; ) {
//            String url = "http://124.115.219.22:8070/DSI23/SQL/StationRTIs";      //电信
////            String url = "http://123.139.59.242:8070/DSI23/SQL/StationRTIs";    //联通
//            String response = "";
//            String satelliteCatlogNum = "46355";
//            String url1 = url + "/" + satelliteCatlogNum;
//            response = HttpClientUtil.doGet(url1);
//            ResponseInfoBO responseInfoBO = JacksonUtil.parseObject(response, ResponseInfoBO.class);
//            List<BStation> stations = stationService.lambdaQuery().eq(BStation::getProviderId, 3).list();
//            List<Long> updateIds = new ArrayList<>();
//            if (null != responseInfoBO) {
//                List<ClientData> data = responseInfoBO.getData();
//                List<String> names = new ArrayList<>();
//                for (ClientData clientData : data) {
//                    String bitMakr = String.valueOf(Long.toHexString(clientData.getStationId())).toUpperCase();
//                    if (!"21550001".equals(bitMakr)) {
//                        BStation station = stationService.lambdaQuery().eq(BStation::getName, clientData.getStationName()).one();
//                        if (null == station) {
//                            station = new BStation();
//                            station.setBitMark(bitMakr);
//                            station.setName(clientData.getStationName());
//                        }
//                        /*如果有英文名直接放入,如果没有则判断是否有同名,如有同名则在同名的基础上后缀数字+1 */
//                        if (null == station.getEnName()) {
//                            String pin = PinyinUtil.getPinyin(clientData.getStationName());
//                            String[] pings = pin.split(" ");
//                            StringBuilder sb = new StringBuilder();
//                            for (String s : pings) {
//                                sb.append(s.substring(0, 1).toUpperCase());
//                            }
//                            BStation bStation = stationService.lambdaQuery().like(BStation::getEnName, sb)
//                                    .orderByDesc(BStation::getEnName).last("limit 1 offset 0").one();
//                            if (null == bStation) {
//                                station.setEnName(sb.toString());
//                            } else {
//                                // 判断英文名中是否包含数字
//                                Boolean isContainNumber = true;
//                                String enName = bStation.getEnName();
//                                isContainNumber = NumberUtil.HasDigit(enName);
//                                if (isContainNumber) {
//                                    Integer num = Integer.parseInt(NumberUtil.getNumbers(enName)) + 1;
//                                    station.setEnName(sb + "_" + num);
//                                } else {
//                                    station.setEnName(sb + "_01");
//                                }
//                            }
//                        }
//                        station.setProviderId(3L);
//                        station.setLongitude(clientData.getLongitude());
//                        station.setLatitude(clientData.getLatitude());
//                        station.setAltitude(clientData.getAltitude());
//                        station.setAntennaAperture(clientData.getAntennaAperture());
//                        station.setManager(clientData.getManager());
//                        station.setManagerMobile(clientData.getManagerMobile());
//                        station.setStatus(clientData.getStatus());
//                        station.setDescription(clientData.getDescription());
//                        station.setIsPassing(clientData.getIsPassing());
//                        station.setCurrentElevation(clientData.getCurrentElevation());
//                        station.setBitMark(bitMakr);
//                        names.add(station.getName());
//                        stationService.saveOrUpdate(station);
//                        updateIds.add(station.getId());
//                        List<Detail> details = clientData.getDetails();
//                        stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, station.getId()).remove();
//                        if (CollectionUtil.isNotEmpty(details)) {
//                            for (Detail detail : details) {
//                                RStationDetail stationDetail = new RStationDetail();
//                                stationDetail.setStationId(station.getId());
//                                stationDetail.setFrequencyChannel(detail.getFrequencyChannel().replaceAll("、", "|"));
//                                stationDetail.setFunction(detail.getFunction().replaceAll("\\+", "|"));
//                                stationDetail.setEirp(detail.getEirp());
//                                stationDetail.setGPerT(detail.getGPerT());
//                                stationDetail.setReceiverSensitivity(detail.getReceiverSensitivity());
//                                stationDetail.setAntennaGain(detail.getAntennaGain());
//                                stationDetail.setMinElevation(detail.getMinElevation());
//                                stationDetail.setMaxElevation(detail.getMaxElevation());
//                                stationDetail.setIsEnabled(station.getStatus());
//                                stationDetailService.saveOrUpdate(stationDetail);
//                            }
//                        }
//                    }
//                }
//                // 如果寰宇地面站减少,减少的地面站状态设置为false
//                List<Long> stationIds = new ArrayList<>();
//                for (BStation station : stations) {
//                    stationIds.add(station.getId());
//                }
//                List<Long> intersection =
//                        stationIds.stream().filter(item -> updateIds.contains(item)).collect(Collectors.toList());
//                stationIds.removeAll(intersection);
//                if (stationIds.size() > 0) {
//                    stationService.lambdaUpdate().in(BStation::getId, stationIds).set(BStation::getStatus, false).update();
//                    stationDetailService.lambdaUpdate().in(RStationDetail::getStationId, stationIds)
//                            .set(RStationDetail::getIsEnabled, false).update();
//                }
//                log.info("地面站: " + names.toString() + "实时信息更新成功");
//            }
//            ThreadUtil.sleep(3600000);
//        }
    }

}
