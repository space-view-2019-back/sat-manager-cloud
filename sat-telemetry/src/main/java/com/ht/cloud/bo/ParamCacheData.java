package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.utils.DateUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-26
 */
@Data
@Builder
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ParamCacheData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 源码值
     */
    private String rawValue;

    /**
     * 源码值转换
     */
    private Double rawValueDetail;

    /**
     * 工程值
     */
    private Double paramValue;

    /**
     * 工程值（描述类型-带详情 非描述类型-带符号）
     */
    private String paramValueDetail;

}
