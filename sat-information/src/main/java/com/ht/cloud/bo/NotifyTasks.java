package com.ht.cloud.bo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ReceiveStatusEnum;
import com.ht.cloud.enums.TaskNotifyTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotifyTasks implements Serializable {
    /**
     *
     */
    private static final long serialVersionUID = 1L;


    /**
     * 运营商 HY-寰宇
     */
    private String provider;


    /**
     * 操作类型
     */
    @NotNull(message = "操作类型必填")
    private TaskNotifyTypeEnum type;


    /**
     * 描述
     */
    private String description;

    /**
     * 任务列表
     */
    @NotEmpty(message = "任务列表必填")
    private List<NotifyTaskDetail> tasks;

}
