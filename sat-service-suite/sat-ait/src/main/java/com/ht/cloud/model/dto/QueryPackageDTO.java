package com.ht.cloud.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.model.entity.STmpkgblock;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryPackageDTO extends PageDTO<STmpkgblock> {

    private static final long serialVersionUID = 1L;

    @NotEmpty(message = "包代号不能为空")
    private List<String> pkgCodeList;

    /**
     * 0x30实时 0x31延时
     */
    private Integer flag;

    /**
     * 开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime  endTime;

    private Set<String> pkgCodeSet;


    /**
     * 是否错误
     */
    private Boolean error;

}
