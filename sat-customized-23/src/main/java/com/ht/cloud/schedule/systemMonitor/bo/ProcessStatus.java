package com.ht.cloud.schedule.systemMonitor.bo;

import lombok.Data;

/**
 * @program: system-monitor
 * @description: 系统运行状况
 * @author: JiachengLai
 * @create: 2021-04-08
 **/

@Data
public class ProcessStatus {
    private String workFlow; // 工作流
    private Boolean isOk; // 是否正常
    private String desc; // 工作状态描述
}
