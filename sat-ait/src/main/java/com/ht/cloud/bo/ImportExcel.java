package com.ht.cloud.bo;

import com.ht.cloud.enums.ExcelJoinType;
import com.ht.cloud.utils.HttpUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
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
