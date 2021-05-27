package com.ht.cloud.sender;

import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

public class InstructionSendCenter {

    /**
     * key-telemetryPlanId value-指令发送线程的Map
     */
    public static Map<Long, InstructionSendThread> satIdSendThreadMap = new HashMap<>();




}
