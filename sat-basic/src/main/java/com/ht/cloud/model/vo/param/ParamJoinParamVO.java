package com.ht.cloud.model.vo.param;

import com.ht.cloud.model.bo.ColumnGroup;
import com.ht.cloud.model.entity.BParamData;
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
    private List<BParamData> paraList = new ArrayList<>();

    /**
     * 键值List
     */
    @Builder.Default
    private List<ColumnGroup> columnList = new ArrayList<>();


}
