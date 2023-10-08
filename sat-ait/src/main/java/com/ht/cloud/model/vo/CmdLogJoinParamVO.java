package com.ht.cloud.model.vo;

import com.ht.cloud.model.bo.ColumnGroup;
import com.ht.cloud.model.entity.SCommandlog;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CmdLogJoinParamVO {

    /**
     * 指令日志
     */
    @Builder.Default
    private List<SCommandlog> logList = new ArrayList<>();

    /**
     * 键值List
     */
    @Builder.Default
    private List<ColumnGroup> columnList = new ArrayList<>();

}
