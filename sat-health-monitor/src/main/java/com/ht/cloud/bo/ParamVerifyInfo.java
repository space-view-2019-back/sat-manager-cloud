package com.ht.cloud.bo;


import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParamVerifyInfo {

    private Long paramId;

    private BParam param;

    private BParamData paramData;

    private Integer verifyNumber;

    private List<Object> valueList;
}
