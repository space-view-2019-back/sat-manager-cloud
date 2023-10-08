package com.ht.cloud.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.Objects;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionParamVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 参数名
     */
    private String paraName;

    /**
     * 源码值
     */
    private String rawValue;

    /**
     * 工程值
     */
    private Double paramValue;

    /**
     * 工程值（描述类型-带详情 非描述类型-带符号）
     */
    private String paramValueDetail;

    /**
     * 星上时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss.SSS", timezone = "GMT+8")
    private Timestamp satelliteTime;

    /**
     * 入库时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss.SSS", timezone = "GMT+8")
    private Timestamp insertTime;

    /**
     * b_param表id
     */
    private Long paramId;

    /**
     * 排序
     */
    private Integer sort;

    public InstructionParamVo(String paraCode, String paraName, Long paramId, Integer sort) {
        super();
        this.paraCode = paraCode;
        this.paraName = paraName;
        this.paramId = paramId;
        this.sort = sort;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        InstructionParamVo other = (InstructionParamVo) obj;
        return Objects.equals(paramId, other.paramId);
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((paramId == null) ? 0 : paramId.hashCode());
        return result;
    }
}