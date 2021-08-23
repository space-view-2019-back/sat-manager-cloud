package com.ht.cloud.service.impl;

import java.sql.Timestamp;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.utils.DateUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import lombok.extern.slf4j.Slf4j;


/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Service
@Slf4j
@DS("tdengine")
public class BParamDataServiceImpl extends ServiceImpl<BParamDataMapper, BParamData> implements IBParamDataService {

    @Autowired
    private BParamDataMapper bParamDataMapper;
    
    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    /**
     * 默认批次提交数量
     */
    private final int DEFAULT_BATCH_SIZE = 5000;
    
    /**
     * 根据卫星id和参数id建立数据库分区
     * @param satelliteId
     * @param paramId
     */
    @Override
    public Integer createSatelliteIdParamIdListPartitionTable(Long satelliteId,Long paramId ) {
         return bParamDataMapper.createSatelliteIdParamIdListPartitionTable(satelliteId,paramId);
    }

    @Override
    public Integer queryException(Long satelliteId) {
        return bParamDataMapper.queryException(satelliteId);
    }
    
    public String getInsertSql(BParamData data) {
        String fmt = "b_param_data_%s_%s  values ('%s','%s',%s,'%s',%s,%s,'%s',%s,'%s')";
        return String.format(fmt, data.getSatelliteId(),data.getParamId(),Timestamp.valueOf(data.getSatelliteTime()),data.getRawValue(),data.getParamValue(),data.getParamValueDetail(),data.getDelayFlag(),data.getErrorFlag(),Timestamp.valueOf(data.getInsertTime()),data.getTelemetryPlanId(),Timestamp.valueOf(data.getFrameDataInsertTime()));
    }

    @Override
    public boolean saveBatch(List<BParamData> entityList) {
        if(CollectionUtil.isEmpty(entityList)) {
            return true;
        }
        try {
            StringBuffer sqlBuff = new StringBuffer(SystemGlobalConstant.INSERT_INTO);
            int count = 0;
            for (int index = 0; index < entityList.size(); index++) {
                BParamData data = entityList.get(index);
                sqlBuff.append(getInsertSql(data));
                count ++;
                if(count == DEFAULT_BATCH_SIZE) {
                    TimeInterval timer = DateUtil.timer();
                    jdbcTemplate.execute(sqlBuff.toString());
                    pushLog(sqlBuff.toString());
                    log.info("statement.execute#{} 耗时# {} ms",count, timer.interval());
                    count = 0;
                    sqlBuff = new StringBuffer(SystemGlobalConstant.INSERT_INTO);
                }
            }
            if(count > 0) {
                TimeInterval timer = DateUtil.timer();
                jdbcTemplate.execute(sqlBuff.toString());
                pushLog(sqlBuff.toString());
                log.info("statement.execute#{} 耗时#{} ms",count,timer.interval());
            }
        } catch (Exception e) {
            log.error(e.getMessage());
            return false;
        }
        return true;
    }
    
    private static boolean pushLog(String sendData) {
//        try {
//            File file = new File("G:\\out\\sql-log.txt");
//            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
//            log.info("write to txt....");
//            output.write(sendData);
//            output.write("\r\n");// 换行
//            output.flush();
//            output.close();
//        } catch (IOException e) {
//            e.printStackTrace();
//        }
        return true;
    }
}
