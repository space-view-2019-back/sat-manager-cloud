package com.ht.cloud.model.bo.excel;

import com.ht.cloud.model.enums.ExcelJoinType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportExcel {

    /**
     * 名称
     */
    private String name;

    /**
     * 字段列表
     */
    private List<String> fieldList;

    /**
     * 字段类型
     */
    private ExcelJoinType joinType;
}
