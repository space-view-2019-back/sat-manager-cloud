package com.ht.cloud.vo;

import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.entity.SCommandlog;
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
