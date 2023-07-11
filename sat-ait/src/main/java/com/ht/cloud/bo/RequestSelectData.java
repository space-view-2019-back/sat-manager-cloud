package com.ht.cloud.bo;

import com.ht.cloud.enums.RequestSelectType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestSelectData {

    @Builder.Default
    private RequestSelectType type = RequestSelectType.SAT;

    @Builder.Default
    private List<RequestSelectDetailData> detailData = new ArrayList<>();

}
