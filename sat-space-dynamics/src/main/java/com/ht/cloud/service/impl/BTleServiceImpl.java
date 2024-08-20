package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTleMapper;
import com.ht.cloud.entity.bo.KeplerianElements;
import com.ht.cloud.entity.bo.StateVector;
import com.ht.cloud.entity.dto.QuerySateFormationDto;
import com.ht.cloud.entity.vo.SateFormationVo;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import com.ht.cloud.utils.orbit.OrbitUtil;
import org.hipparchus.util.FastMath;
import org.orekit.time.AbsoluteDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;


/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-09-02
 */
@Service
public class BTleServiceImpl extends ServiceImpl<BTleMapper, BTle> implements IBTleService {

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private BTleMapper tleMapper;

    @Override
    public SateFormationVo sateFormation(QuerySateFormationDto sateFormationDto) {
        Map<String, Long> satellteMap = enumerateService.pushEfSatelliteMap();
        Map<Long, BTle> satellteTleMap = getLastNewTle(satellteMap.values().stream().toList());
        if (satellteTleMap.size() != satellteMap.size()) {
            log.error("未匹配多相应的Tle");
            return null;
        }
        Long sateIdA = satellteMap.get("1018"), sateIdB = satellteMap.get("1019"), sateIdC = satellteMap.get("101A");
        BTle tleA = satellteTleMap.get(sateIdA), tleB = satellteTleMap.get(sateIdB), tleC = satellteTleMap.get(sateIdC);

        AbsoluteDate absoluteDate = AbsoluteDateUtil.utcToAbsoluteDate(sateFormationDto.getSatelliteTime());
        double argumentOfLatitude = OrbitUtil.forecastArgumentOfLatitude(new BTle(tleA.getTleLine1(), tleA.getTleLine2()), absoluteDate);

        double rad = FastMath.toDegrees(argumentOfLatitude);

        StateVector stateVectorA = OrbitUtil.forecastStateVectorByTle(tleA, sateFormationDto.getSatelliteTime()),
                stateVectorB = OrbitUtil.forecastStateVectorByTle(tleB, sateFormationDto.getSatelliteTime()),
                stateVectorC = OrbitUtil.forecastStateVectorByTle(tleC, sateFormationDto.getSatelliteTime());


        Double distanceAB = Math.sqrt(Math.pow((stateVectorA.getX() - stateVectorB.getX()) / 1000, 2)
                + Math.pow((stateVectorA.getY() - stateVectorB.getY()) / 1000, 2)
                + Math.pow((stateVectorA.getZ() - stateVectorB.getZ()) / 1000, 2)),
                distanceAC = Math.sqrt(Math.pow((stateVectorA.getX() - stateVectorC.getX()) / 1000, 2)
                        + Math.pow((stateVectorA.getY() - stateVectorC.getY()) / 1000, 2)
                        + Math.pow((stateVectorA.getZ() - stateVectorC.getZ()) / 1000, 2)),
                distanceBC = Math.sqrt(Math.pow((stateVectorB.getX() - stateVectorC.getX()) / 1000, 2)
                        + Math.pow((stateVectorB.getY() - stateVectorC.getY()) / 1000, 2)
                        + Math.pow((stateVectorB.getZ() - stateVectorC.getZ()) / 1000, 2));

        KeplerianElements elementA = OrbitUtil.getKeplerianElements(tleA, absoluteDate), elementB = OrbitUtil.getKeplerianElements(tleB, absoluteDate), elementC = OrbitUtil.getKeplerianElements(tleC, absoluteDate);
        Double phaseBC = (FastMath.toDegrees(elementB.getArgumentOfPerigee()) - FastMath.toDegrees(elementC.getArgumentOfPerigee())) * elementB.getSemiMajorAxis() / 1000;

        boolean formation = isSuccessSemiMajorAxis(elementA)
                && isSuccessSemiMajorAxis(elementB)
                && isSuccessSemiMajorAxis(elementC)
                && (distanceAB > 100 && distanceAB < 140)
                && (distanceAC > 80 && distanceAC < 120)
                && (distanceBC > 80 && distanceBC < 120)
                && phaseBC > 10;

        SateFormationVo sateFormationVo = sateFormationDto.transVo();
        sateFormationVo.setObitStatus((rad > 90 && rad < 270) ? "D" : "A");
        sateFormationVo.setDistanceAB(distanceAB);
        sateFormationVo.setDistanceAC(distanceAC);
        sateFormationVo.setDistanceBC(distanceBC);
        sateFormationVo.setPhaseBC(phaseBC);
        sateFormationVo.setFormation(formation);

        return sateFormationVo;
    }

    private boolean isSuccessSemiMajorAxis(KeplerianElements elements) {
        double calc = elements.getSemiMajorAxis() - 6378140;
        return calc > 550000 && calc < 560000;
    }


    public Map<Long, BTle> getLastNewTle(List<Long> satIdList) {
        return tleMapper.getLastNewTle(satIdList).stream().collect(Collectors.toMap(BTle::getSatelliteId, Function.identity()));
    }
}
