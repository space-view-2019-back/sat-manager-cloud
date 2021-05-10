package com.ht.cloud;

import cn.hutool.core.util.IdUtil;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.service.IBInstructionService;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatTaskApplicationTests {
    @Autowired
    private IBInstructionService instructionService;

    @Test
    public void test() {
        instructionService.list().forEach(instruction -> {
            BInstruction ins = instructionService.getById(instruction.getId());
            instructionService.lambdaUpdate().eq(BInstruction::getCode, ins.getCode())
                    .eq(BInstruction::getSatelliteId, ins.getSatelliteId())
                    .set(BInstruction::getId, IdUtil.getSnowflake(0, 0).nextId())
                    .update();
        });
    }

}
