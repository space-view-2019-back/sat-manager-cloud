 package com.ht.cloud.handle;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.util.ServiceUtil;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

@AllArgsConstructor
@Data
@Slf4j
public abstract class ImageProcessor extends Thread{
     
     protected BSatellite satellite;
     
     protected String filePath;
     
     protected String outPath;

     public abstract void startParse();
     
     public void run() {
         log.info("{} 开始处理： {}",satellite.getCnName(),filePath);
         try {
             this.startParse();
             log.info("{} 完成处理： {}",satellite.getCnName(),filePath);
         }catch (Exception e) {
            log.error(e.getMessage(),e);
         }finally {
             ServiceUtil.getRedisService().del(getRedisKey());
         }
     }
     
     public String getRedisKey() {
         return String.format(RedisGlobalConstant.STRING_SMC_IMAGE_PROCESSOR_FILE,satellite.getId(),filePath);
     }
}
