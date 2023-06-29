package com.ht.cloud.dto;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.SParadata;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryPkgParamDTO {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */
    @NotNull(message = "卫星ID必传")
    private Long  satelliteGuid;

    /**
     * 包时
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    @NotNull(message = "包时必传")
    private LocalDateTime pkgTime;

    @NotBlank(message = "包代号必传")
    private String pkgCode;

}
