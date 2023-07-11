package com.ht.cloud.vo;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.bo.TimeGroup;
import com.ht.cloud.entity.SCommandlog;
import lombok.*;

import java.time.LocalDateTime;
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
