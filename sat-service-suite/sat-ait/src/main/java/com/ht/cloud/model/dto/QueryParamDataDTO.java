package com.ht.cloud.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.model.entity.SParadata;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryParamDataDTO extends PageDTO<SParadata> {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卫星ID必传")
    private List<String> paramCodeList;

    /**
     * 0x30实时 0x31延时
     */
    private Integer flag;

    /**
     * 是否关联指令查询（queryForTable接口用）
     */
    private boolean showInstructionInfo;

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

}
