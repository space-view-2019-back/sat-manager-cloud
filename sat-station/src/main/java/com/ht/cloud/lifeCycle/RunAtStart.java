package com.ht.cloud.lifeCycle;

import com.ht.cloud.bo.ClientData;
import com.ht.cloud.bo.Detail;
import com.ht.cloud.bo.ResponseInfoBO;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRStationDetailService;
import com.ht.cloud.utils.HttpClientUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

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
//        new Thread(() -> {
//            this.updateStationRealTimeInfo();
//        }).start();
    }

    private void updateStationRealTimeInfo() {
        for (; ; ) {
            try {
                List<BSatellite> satelliteList = satelliteService.list();
                for (BSatellite satellite : satelliteList) {
                    String satelliteCatlogNum = satellite.getCatalogNumber();
//                    String satelliteCatlogNum= "4444";
                    String url = "http://124.115.219.22:8070/DSI23/SQL/StationRTIs";
                    String response = "";
                    if (null != satelliteCatlogNum && !"".equals(satelliteCatlogNum)) {
                        String url1 = url + "/" + satelliteCatlogNum;
                        response = HttpClientUtil.doGet(url1);
                        log.info(JacksonUtil.toJsonString(response));
                    } else {
                        response = HttpClientUtil.doGet(url);
                        log.info("查询所有站点数据 : " + response);
                    }
                    ResponseInfoBO responseInfoBO = null;
                    try {
                        responseInfoBO = JacksonUtil.parseObject(response, ResponseInfoBO.class);
                    } catch (Exception e) {
                        log.info("..............................错误");
                    }
                    if (null != responseInfoBO) {
                        List<ClientData> data = responseInfoBO.getData();
                        for (ClientData clientData : data) {
                            BStation station1 = stationService.getById(clientData.getStationId());
                            if (null == station1) {
                                return;
                            }
                            station1.setId(clientData.getStationId());
                            station1.setName(clientData.getStationName());
                            station1.setProviderId(clientData.getProvider());
                            station1.setLongitude(clientData.getLongitude());
                            station1.setLatitude(clientData.getLatitude());
                            station1.setAltitude(clientData.getAltitude());
                            station1.setAntennaAperture(clientData.getAntennaAperture());
                            station1.setManager(clientData.getManager());
                            station1.setManagerMobile(clientData.getManagerMobile());
                            station1.setStatus(clientData.getStatus());
                            station1.setDescription(clientData.getDescription());
                            station1.setIsPassing(clientData.getIsPassing());
                            station1.setCurrentElevation(clientData.getCurrentElevation());
                            stationService.saveOrUpdate(station1);
                            List<Detail> details = clientData.getDetails();
                            for (Detail detail : details) {
                                RStationDetail stationDetail = stationDetailService.lambdaQuery()
                                        .eq(RStationDetail::getStationId, station1.getId())
                                        .eq(RStationDetail::getFunction, detail.getFunction())
                                        .one();
                                if (null == stationDetail) {
                                    return;
                                }
                                stationDetail.setFrequencyChannel(detail.getFrequencyChannel());
                                stationDetail.setGPerT(detail.getGPerT());
                                stationDetail.setEirp(detail.getEirp());
                                stationDetail.setReceiverSensitivity(detail.getReceiverSensitivity());
                                stationDetail.setAntennaGain(detail.getAntennaGain());
                                stationDetail.setMinElevation(detail.getMinElevation());
                                stationDetail.setMaxElevation(detail.getMaxElevation());
                                stationDetailService.saveOrUpdate(stationDetail);
                            }
                            log.info("同步地面站: {} 信息以及详情中............", station1.getName());
                        }
                    }
                    ThreadUtil.safeSleep(5000);
                }
            } catch (Exception e) {
                log.info("同步地面站详情失败!!", e);
            }
        }
    }
}
