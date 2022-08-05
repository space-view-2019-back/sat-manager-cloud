package com.ht.cloud.dto.release;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDate;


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
     * 内容
     */
    @NotBlank(message = "内容不能为空")
    private String content;

    /**
     * 发布时间
     */
    @NotNull(message = "发布时间不能为空")
    private LocalDate releaseTime;

}
