 package com.ht.cloud.handle;

import java.io.File;

import com.ht.cloud.bo.DataTransFileInfo;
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
     
     protected DataTransFileInfo fileInfo;

     public abstract void startParse();
     
     public void run() {
         log.info("{} 开始处理： {}",satellite.getCnName(),fileInfo.getSroucePath());
         try {
             this.startParse();
             log.info("{} 完成处理： {}",satellite.getCnName(),fileInfo.getSroucePath());
         }catch (Exception e) {
            log.error(e.getMessage(),e);
         }finally {
             new File(fileInfo.getSroucePath()).delete();
             ServiceUtil.getRedisService().del(getRedisKey());
         }
     }
     
     public String getRedisKey() {
         return String.format(RedisGlobalConstant.STRING_SMC_IMAGE_PROCESSOR_FILE,satellite.getId(),fileInfo.getSroucePath());
     }
}
