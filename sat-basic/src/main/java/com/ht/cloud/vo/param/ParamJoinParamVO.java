package com.ht.cloud.vo.param;

import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.entity.BParamData;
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
