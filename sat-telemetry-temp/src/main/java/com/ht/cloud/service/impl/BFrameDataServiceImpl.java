package com.ht.cloud.service.impl;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Timestamp;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BFrameDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.service.IBFrameDataService;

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
public class BFrameDataServiceImpl extends ServiceImpl<BFrameDataMapper, BFrameData> implements IBFrameDataService {

    @Autowired
    BFrameDataMapper frameDataMapper;

    @Override
    public void createSatelliteIdListPartitionTable(Long satelliteId) {
        try {
            frameDataMapper.createSatelliteIdListPartitionTable(satelliteId);
            log.info("创建表名为b_frame_data_" + satelliteId + "的分区");
        } catch (Exception e) {
            // log.error("ERROR：创建表名为b_param_data_" + satelliteId + "的分区失败！", e);
        }
    }

    @Override
    public boolean save(BFrameData ety) {
        try {
            ety.setInsertTimeTamp(Timestamp.valueOf(ety.getInsertTime()));
            if(null != ety.getSatelliteTime()) {
                ety.setSatelliteTimeTamp(Timestamp.valueOf(ety.getSatelliteTime())); 
            }
        }catch (Exception e) {
           putToText(String.format("星时异常:%s \n", ety.getFrameData()));
           return true;
        }
        return  1 == frameDataMapper.save(ety);
    }
    
    private synchronized static boolean putToText(String sendData) {
        try {
            File file = new File("G:\\out\\errro_data.txt");
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
            output.write(sendData);
            output.flush();
            output.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return true;
    }

    @Override
    public List<BFrameData> exueteQuery(LambdaQueryChainWrapper<BFrameData> lambdaQuery) {
         return lambdaQuery.list();
    }
}
