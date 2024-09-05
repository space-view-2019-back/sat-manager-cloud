package com.ht.cloud.model.vo;

import com.ht.cloud.model.bo.ColumnGroup;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ParamGroupTableVO {

    private static final long serialVersionUID = 1L;


    /**
     * 日志
     */
    @Builder.Default
    private List<ParamDataTableVO> paraList = new ArrayList<>();

    /**
     * 键值List
     */
    @Builder.Default
    private List<ColumnGroup> columnList = new ArrayList<>();

}
