package com.ht.cloud.dto.release;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;



@Data
public class ReleaseLogDTO {

    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 标题
     */
    @NotBlank(message = "标题不能为空")
    private String title;

    /**
     * 标题
     */
    @NotBlank(message = "标题不能为空")
    private String version;

    /**
     * 内容
     */
    @NotBlank(message = "内容不能为空")
    private String content;

}
