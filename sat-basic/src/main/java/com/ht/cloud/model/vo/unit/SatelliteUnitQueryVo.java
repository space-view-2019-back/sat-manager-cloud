package com.ht.cloud.model.vo.unit;

import com.ht.cloud.model.vo.SelectVO;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class SatelliteUnitQueryVo {


    private List<String> unitGroupList;

    private List<SelectVO> unitGroupVoList;

    public SatelliteUnitQueryVo(List<SelectVO> unitGroupVoList) {
        this.unitGroupVoList = unitGroupVoList;
        this.unitGroupList = new ArrayList<>();
    }
}
