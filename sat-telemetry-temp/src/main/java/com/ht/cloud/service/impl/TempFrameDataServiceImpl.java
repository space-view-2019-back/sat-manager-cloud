package com.ht.cloud.service.impl;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.dao.mapper.BFrameDataMapper;
import com.ht.cloud.dao.mapper.TBFrameDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.TempFrameDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
@Slf4j
@Service
@DS("postgresql")
public class TempFrameDataServiceImpl extends ServiceImpl<BFrameDataMapper, BFrameData> implements TempFrameDataService {

    @Autowired
    TBFrameDataMapper frameDataMapper;
    
    @Autowired
    IBSatelliteService satelliteService;
    
    @Autowired
    IRedisService redisService;

    @Override
    public void queryPgDataInsertToTD(int count) {
        String redisKey = "SMC:queryPgDataInsertToTD";
         List<BSatellite> satList =  satelliteService.lambdaQuery().eq(BSatellite::getId, 1L).list();
         for (BSatellite bSatellite : satList) {
          Object valObj =  redisService.hGet(redisKey, bSatellite.getId().toString());
          if(null == valObj) {
              valObj = 1000000001L;
          }
          log.info("开始查询 {}#{} 可导入数据。。。。。。",bSatellite.getCnName(),bSatellite.getId());
          List<BFrameData> dataList =  frameDataMapper.queryFrameData(bSatellite.getId(), Long.valueOf(valObj.toString()));
          if(CollectionUtil.isEmpty(dataList)) {
              log.info("{}#{} 可导入数据为空",bSatellite.getCnName(),bSatellite.getId());
              continue;
          }
          log.info("{}#{} 可导入数据为{}条",bSatellite.getCnName(),bSatellite.getId(),dataList.size());
          Integer index = 1;
          for (BFrameData data : dataList) {
              log.info("@@{}@@{}#{} 开始解析导入{}#{}",count+1,bSatellite.getCnName(),bSatellite.getId(),index,data.getFrameData());
        //              pushLog("G:\\out\\tel-add-log.txt",data.getFrameData());
              try {
                new SuSatTypeTelemetryFrame(data.getSatelliteId(), data.getFrameData(),data.getInsertTime(),false, data.getTelemetryPlanId()==null ?0L : data.getTelemetryPlanId())
                      .unpack();
                ThreadUtil.safeSleep(20);
                redisService.hSet(redisKey, bSatellite.getId().toString(),data.getId());
                index++;
                count++;
            } catch (Exception e) {
                pushLog("G:\\out\\tel-error-log.txt",JacksonUtil.toJsonString(data));
            }
          }
          queryPgDataInsertToTD(count);
         }
    }

    private static synchronized boolean pushLog(String path,String sendData) {
        try {
            File file = new File(path);
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
            log.info("write to txt....");
            output.write(sendData);
            output.write("\r\n");// 换行
            output.flush();
            output.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return true;
   }
}
