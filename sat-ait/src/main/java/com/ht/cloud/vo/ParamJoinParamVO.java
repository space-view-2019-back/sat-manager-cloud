package com.ht.cloud.vo;

import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.entity.SParadata;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ParamJoinParamVO {

    /**
     * 指令日志
     */
    @Builder.Default
    private List<SParadata> paraList = new ArrayList<>();

    /**
     * 键值List
     */
    @Builder.Default
    private List<ColumnGroup> columnList = new ArrayList<>();

}
