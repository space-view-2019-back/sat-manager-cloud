package com.ht.cloud.service.impl;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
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
import cn.hutool.core.util.RandomUtil;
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
    final String insertTimeKey = "SMC:importPg:insertTime:%s";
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
              String dateFmt = DateUtil.format(data.getInsertTime(), "yyyy_MM_dd_HH_mm_ss_SSS");
              String checkTimeKey = String.format(insertTimeKey, dateFmt);
              /*redis 里面含有已经插入的时间*/
              if(null != redisService.get(checkTimeKey)) {
                  /*星时为空，产生随机秒，作为毫秒，追加到插入时间*/
                  int randInt =  RandomUtil.randomInt(666);
                  /*星时不为空,拿星时的秒数，作为毫秒数，追加到插入时间*/
                  if(null != data.getSatelliteTime()) {
                      randInt = Integer.valueOf(DateUtil.format(data.getInsertTime(), "ss"));
                  }
                  data.setInsertTime(data.getInsertTime().plusNanos(randInt*1000*1000));
              }else {
                  /*放2分钟*/
                  redisService.set(checkTimeKey, checkTimeKey,2*60);
              }
              log.info("@@{}@@{}#{} 开始解析导入{}#{}",count+1,bSatellite.getCnName(),bSatellite.getId(),index,data.getFrameData());
//               pushLog("D:\\out\\tel-add-log.txt",data.getFrameData());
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
            if(!file.exists()) {
                file.mkdirs();
            }
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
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
