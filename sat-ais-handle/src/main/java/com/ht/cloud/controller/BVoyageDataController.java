package com.ht.cloud.controller;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.ship.QueryAreaShipDto;
import com.ht.cloud.model.entity.BVoyageData;
import com.ht.cloud.model.entity.BVoyagePointData;
import com.ht.cloud.model.vo.ship.ShipInfoVo;
import com.ht.cloud.model.vo.ship.ShipPointVo;
import com.ht.cloud.service.IBVoyageDataService;
import com.ht.cloud.service.IBVoyagePointDataService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@RestController
@RequestMapping("/voyageData")
public class BVoyageDataController {

    @Autowired
    private IBVoyageDataService voyageDataService;

    @Autowired
    private IBVoyagePointDataService voyagePointDataService;

    /**
     * 检索船只信息
     *
     * @param item
     * @return
     */
    @PostMapping("queryShip")
    public CommonResponse<List<ShipInfoVo>> queryShip(@RequestParam(value = "item", required = false) String item) {
        return CommonResponse.success(voyageDataService.queryShip(item));
    }

    /**
     * 船只总计
     *
     * @return
     */
    @GetMapping("pointTotal")
    public CommonResponse<?> pointTotal() {
        return CommonResponse.success(voyageDataService.count());
    }

    /**
     * 区域船只
     *
     * @param areaShipDto
     * @return
     */

    @PostMapping("queryArea")
    public CommonResponse<List<ShipPointVo>> queryArea(@RequestBody @Valid QueryAreaShipDto areaShipDto) {
        return CommonResponse.success(voyageDataService.queryArea(areaShipDto));
    }


    /**
     * 船只信息
     *
     * @param mmsi
     * @return
     */
    @PostMapping("shipInfo")
    public CommonResponse<BVoyageData> shipInfo(@RequestParam(value = "mmsi", required = false) String mmsi) {
        BVoyageData voyageData = voyageDataService.lambdaQuery().eq(BVoyageData::getMmsi, mmsi).one();
        if (ObjectUtil.isNull(voyageData)) {
            return CommonResponse.error("未匹配到船只");
        }
        BVoyagePointData voyagePointData = voyagePointDataService.lambdaQuery().eq(BVoyagePointData::getMmsi, mmsi).one();
        if (ObjectUtil.isNotNull(voyagePointData)) {
            voyageData.setTimestamp(voyagePointData.getUpdateTime());
        }
        return CommonResponse.success(voyageData);
    }
}
