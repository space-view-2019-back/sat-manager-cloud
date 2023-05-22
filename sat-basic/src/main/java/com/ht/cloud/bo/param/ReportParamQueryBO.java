package com.ht.cloud.bo.param;

import cn.hutool.core.util.IdUtil;
import com.ht.cloud.enums.ReportTotalTypeEnum;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
public class ReportParamQueryBO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "统计类型必填")
    private ReportTotalTypeEnum totalType;

    @NotNull(message = "参数ID")
    private Long paramId;

    /**
     * 1-20 取值范围
     * 1,2,3 多个状态
     */
    @NotEmpty(message = "校验信息必填")
    @Pattern(regexp = "^[0-9,-.]{1,30}$", message = "关联参数，传参错误!! eg:1,2,3")
    private String validInfo;

    private List<ReportParamQueryBO> joinParamList = new ArrayList<>();

    /**
     * 保存时生成
     */
    private String paramDesc;

}
