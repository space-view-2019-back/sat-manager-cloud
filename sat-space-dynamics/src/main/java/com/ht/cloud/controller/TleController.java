package com.ht.cloud.controller;

import cn.hutool.core.comparator.CompareUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.exceptions.InvalidEventException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.geo.ImagingVisibilityResult;
import com.ht.cloud.model.bo.geo.StationVisibilityResult;
import com.ht.cloud.model.bo.geo.TLE;
import com.ht.cloud.model.dto.ImagingAnalysisConditionDTO;
import com.ht.cloud.model.dto.StationVisibilityAnalysisDTO;
import com.ht.cloud.model.dto.tle.QueryTleDTO;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.utils.*;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import com.ht.cloud.utils.geojson.GeoToolsUtil;
import com.ht.cloud.utils.imaging.AreaVisibilityAnalysisUtil;
import com.ht.cloud.utils.imaging.FovUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.hipparchus.geometry.euclidean.threed.RotationOrder;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.util.FastMath;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import org.orekit.attitudes.LofOffset;
import org.orekit.frames.LOFType;
import org.orekit.geometry.fov.DoubleDihedraFieldOfView;
import org.orekit.geometry.fov.FieldOfView;
import org.orekit.orbits.Orbit;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * @program: sat_manager
 * @description: Orekit Controller
 * @author: JiachengLai
 * @create: 2020-06-28
 **/

@Slf4j
@RestController
@RequestMapping("/tle")
public class TleController {

    @Autowired
    private IBTleService tleService;

    /**
     * 查询卫星固定时间段的TLE
     * @param queryTleDTO
     * @return
     */
    @RequestMapping("/query")
    public CommonResponse<List<BTle>> query(@RequestBody @Valid QueryTleDTO queryTleDTO) {
       return CommonResponse.success(tleService.lambdaQuery().eq(BTle::getSatelliteId,queryTleDTO.getSatelliteId())
                .between(BTle::getTleTime,queryTleDTO.getStartTime(),queryTleDTO.getEndTime()).list());
    }

}
