package com.ht.cloud.lifecycle;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IRedisService;
import lombok.extern.log4j.Log4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Log4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IBParamDataService paramDataService;

    @Autowired
    IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {
        this.partitionTable();
    }

    /**
     * 创建b_frame_data表和b_param_data表的satellite_id List分区
     */
    private void partitionTable() {
        /*从Redis里获取数据,判断数据,进行表分区*/
        // String paramList = (String) redisService.get("bParamList");
        //  List<BParam> bParamList = JacksonUtil.parseObject(paramList, new TypeReference<List<BParam>>() {
        // });

        List<BSatellite> satellites = new ArrayList<>();
        BSatellite ety = new BSatellite();
        ety.setId(1L);
        satellites.add(ety);
        satellites.forEach(item -> {
            Long satelliteId = item.getId();
            paramDataService.createSatelliteIdListPartitionTable(satelliteId.intValue());
        });
        satellites.forEach(item -> {
            Long satelliteId = item.getId();
            paramDataService.createInsertTimeRangePartitionTable(satelliteId.intValue());
        });

    }
}
