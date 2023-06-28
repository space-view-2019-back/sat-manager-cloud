package com.ht.cloud.bo;

import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.utils.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestSelectDetailData {

    private String styleCode;

    private String batchCode;

    private String satCode;

    @Override
    public String toString() {
        return String.format("%s_%s_%s",styleCode, StrUtil.isEmpty(batchCode)?StrUtil.AT:batchCode,satCode);
    }
}
