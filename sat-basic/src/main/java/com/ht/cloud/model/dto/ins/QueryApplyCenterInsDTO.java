package com.ht.cloud.model.dto.ins;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.model.vo.ins.InstructionApplyLog;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class QueryApplyCenterInsDTO extends Page<InstructionApplyLog> {


    @JsonIgnore
    private LocalDateTime startTime;

    @JsonIgnore
    private LocalDateTime endTime;

    @JsonIgnore
    private Long loginId;

}
