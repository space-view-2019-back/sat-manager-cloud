package com.ht.cloud.lifeCycle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
import com.ht.cloud.bo.ClientData;
import com.ht.cloud.bo.Detail;
import com.ht.cloud.bo.ResponseInfoBO;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRStationDetailService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HttpClientUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRStationDetailService stationDetailService;

    @Override
    public void run(ApplicationArguments args) {
        //开启新线程更新地面站信息
        new Thread(() -> {
            this.updateStationRealTimeInfo();
        }).start();
    }

    private void updateStationRealTimeInfo() {
        for (; ; ) {
            String url = "http://124.115.219.22:8070/DSI23/SQL/StationRTIs";
            String satelliteCatlogNum = "46355";
            String response = "";
            if (null != satelliteCatlogNum && !"".equals(satelliteCatlogNum)) {
                String url1 = url + "/" + satelliteCatlogNum;
                response = HttpClientUtil.doGet(url1);
            } else {
                response = HttpClientUtil.doGet(url);
            }
            ResponseInfoBO responseInfoBO = JacksonUtil.parseObject(response, ResponseInfoBO.class);
            List<String> stationNames = new ArrayList<>();
            if (null != responseInfoBO) {
                List<ClientData> data = responseInfoBO.getData();
                for (ClientData clientData : data) {
                    String bitMakr = String.valueOf(Long.toHexString(clientData.getStationId())).toUpperCase();
                    if (!"21550001".equals(bitMakr)) {
                        BStation station = stationService.lambdaQuery().eq(BStation::getBitMark, bitMakr).one();
                        stationNames.add(station.getName());
                        if (null == station) {
                            station = new BStation();
                            station.setBitMark(bitMakr);
                        }
                        station.setName(clientData.getStationName());
                        if (null == station.getEnName()) {
                            String pin = PinyinUtil.getPinyin(clientData.getStationName());
                            String[] pings = pin.split(" ");
                            StringBuilder sb = new StringBuilder();
                            for (String s : pings) {
                                sb.append(s.substring(0, 1).toUpperCase());
                            }
                            station.setEnName(sb.toString());
                        }
                        station.setProviderId(3L);
                        station.setLongitude(clientData.getLongitude());
                        station.setLatitude(clientData.getLatitude());
                        station.setAltitude(clientData.getAltitude());
                        station.setAntennaAperture(clientData.getAntennaAperture());
                        station.setManager(clientData.getManager());
                        station.setManagerMobile(clientData.getManagerMobile());
                        station.setStatus(clientData.getStatus());
                        station.setDescription(clientData.getDescription());
                        station.setIsPassing(clientData.getIsPassing());
                        station.setCurrentElevation(clientData.getCurrentElevation());
                        stationService.saveOrUpdate(station);
                        List<Detail> details = clientData.getDetails();
                        if(CollectionUtil.isNotEmpty(details)){
                            for (Detail detail : details) {
                                RStationDetail stationDetail = stationDetailService.lambdaQuery()
                                        .eq(RStationDetail::getStationId, station.getId())
                                        .eq(RStationDetail::getFunction, detail.getFunction().replaceAll("\\+","|"))
                                        .one();
                                if (null == stationDetail) {
                                    stationDetail = new RStationDetail();
                                }
                                try {
                                    stationDetail.setStationId(station.getId());
                                } catch (Exception e) {
                                    e.printStackTrace();
                                }
                                stationDetail.setFrequencyChannel(detail.getFrequencyChannel().replaceAll("、","|"));
                                stationDetail.setFunction(detail.getFunction().replaceAll("\\+","|"));
                                stationDetail.setEirp(detail.getEirp());
                                stationDetail.setGPerT(detail.getGPerT());
                                stationDetail.setReceiverSensitivity(detail.getReceiverSensitivity());
                                stationDetail.setAntennaGain(detail.getAntennaGain());
                                stationDetail.setMinElevation(detail.getMinElevation());
                                stationDetail.setMaxElevation(detail.getMaxElevation());
                                stationDetailService.saveOrUpdate(stationDetail);
                            }
                        }
                    }
                }
                log.info("地面站"+stationNames.toString()+"信息更新成功" + DateUtil.toDate(LocalDateTime.now()));
            }
            ThreadUtil.sleep(3600000);
        }
    }
}
