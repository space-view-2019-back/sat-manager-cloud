package com.ht.cloud.vo;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.entity.SParadata;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
