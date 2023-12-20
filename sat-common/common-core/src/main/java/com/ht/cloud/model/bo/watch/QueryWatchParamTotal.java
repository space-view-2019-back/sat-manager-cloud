package com.ht.cloud.model.bo.watch;

import jakarta.validation.constraints.NotNull;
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
public class QueryWatchParamTotal {

    @NotNull(message = "是否查询详情" + "必填")
    private List<QueryWatchTime> queryWatchTimeList;

    @NotNull(message = "是否查询详情" + "必填")
    private boolean queryDetail;


    public QueryWatchParamTotal(boolean queryDetail) {
        this.queryDetail = queryDetail;
        this.queryWatchTimeList = new ArrayList<>();
    }
}
