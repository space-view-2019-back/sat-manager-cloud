package com.ht.cloud.model.vo.push;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@Data
@NoArgsConstructor
public class ShipReceiveTotalVo {

    private List<String> labelList;

    private List<ShipReceiveDetailVo> detailList;

    public ShipReceiveTotalVo(List<String> labelList) {
        this.labelList = labelList;
        this.detailList = new ArrayList<>();
    }

}
