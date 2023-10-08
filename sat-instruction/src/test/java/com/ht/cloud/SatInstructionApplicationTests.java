package com.ht.cloud;

import com.ht.cloud.model.bo.instruction.InstructionFactory;
import com.ht.cloud.model.bo.instruction.UploadInstruction;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-23
 **/


@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatInstructionApplicationTests {

    @Test
    public void test() {
        InstructionFactory instructionFactory = new InstructionFactory(13L);
        UploadInstruction instruction = new UploadInstruction();
        instruction.setContent("55 00 BB D1 00 00 02 00 00 00 00 00 00 00 00 00 00 00 00 00 00 04 00 00 00 03 00 00 00 00 00 00 00 00 00 00 20 00 00 00 00 10 00 00 00 00 00 00 00 00 00 00 20 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 07 C7 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00");
        instruction.setChannelCode("19");
        instruction.setContent(StrUtil.deleteWhitespace(instruction.getContent()));
        String dataBlock = instructionFactory.generateDataBlock(instruction);
    }
}