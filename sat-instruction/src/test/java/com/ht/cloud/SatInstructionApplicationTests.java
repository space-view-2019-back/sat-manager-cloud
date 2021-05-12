package com.ht.cloud;

import com.ht.cloud.bo.instruction.InstructionFactory;
import com.ht.cloud.bo.CRTInstructionData;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-23
 **/


@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatInstructionApplicationTests {

    @Test
    public void test() {
        InstructionFactory instructionFactory = new InstructionFactory(2L);

        String indirectInstruction = instructionFactory.generateIndirectInstruction("314101AA");
        System.out.println(new CRTInstructionData(indirectInstruction).toString());

        String indirectInstruction1 = instructionFactory.generateIndirectInstruction("2A03AAAA");
        System.out.println(new CRTInstructionData(indirectInstruction1).toString());

        InstructionFactory susatInstructionFactory = new InstructionFactory(1L);
        Map<Long, String> configMap = new HashMap<>();
        configMap.put(8L, "数传速率切至25Mbps");
        configMap.put(10L, "数传压缩单元顺序回放");
        // configMap.put(12L, "白天");
        configMap.put(12L, "黑夜");
        String indirectInstruction3 = susatInstructionFactory.generateInstructionBlock(1L, configMap, "2020-12-08 12:00:00", "2020-12-09 18:00:00");
        System.out.println(new CRTInstructionData(indirectInstruction3).toString());
    }
}