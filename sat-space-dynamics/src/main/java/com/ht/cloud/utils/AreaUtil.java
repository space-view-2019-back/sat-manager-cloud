package com.ht.cloud.utils;

import com.ht.cloud.model.bo.geo.Line;
import com.ht.cloud.model.bo.geo.Location;

import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 区域处理工具类
 * @author: JiachengLai
 * @create: 2022-04-24
 **/

public class AreaUtil {

    /**
     * 可见结果区域拼接，结果经度在前纬度在后数组
     */
    public static double[][] concat(List<double[][]> visibleResults) {
        List<double[]> concatResult = new ArrayList<>();

        /* 开始时，正向搜寻 */
        int visibleResultsNum = visibleResults.size();
        for (int i = 0; i < visibleResultsNum; i++) {
            double[][] currentVisible = visibleResults.get(i);
            if (i == 0) {
                concatResult.add(currentVisible[0]);
            }
            concatResult.add(currentVisible[1]);
            concatResult.add(currentVisible[2]);
        }

        /* 找到最后一个节点后，逆向搜寻 */
        for (int i = visibleResultsNum - 1; i >= 0; i--) {
            double[][] currentVisible = visibleResults.get(i);
            concatResult.add(currentVisible[3]);
            concatResult.add(currentVisible[0]);
        }

        return concatResult.toArray(new double[0][]);
    }

    /**
     * 判断2个区域是否重合
     *
     * @param args
     */
    public static void main(String[] args) {
        //区域1-多边形
        List<Location> locations1 = new ArrayList<>();
        locations1.add(new Location(111.9287109375, 23.543845136505844));
        locations1.add(new Location(117.6416015625, 23.543845136505844));
        locations1.add(new Location(117.6416015625, 25.12539261151203));
        locations1.add(new Location(111.9287109375, 25.12539261151203));

        List<Location> locations2 = new ArrayList<>();
        locations2.add(new Location(122.98095703125, 22.28909641872304));
        locations2.add(new Location(127.19970703125, 22.28909641872304));
        locations2.add(new Location(127.19970703125, 25.304303764403617));
        locations2.add(new Location(122.98095703125, 25.304303764403617));

        boolean a = isCoincide(locations1, locations2);
        System.out.println("是否存在重合区域:" + a);

    }

    public static boolean isCoincide(List<Location> locationList, List<Location> locationList2) {
        //获取多边形的线段
        List<Line> lineList = getLines(locationList);
        //获取多边形的线段
        List<Line> lineList2 = getLines(locationList2);
        //判断是否相交
        boolean isIntersect = isIntersect(lineList, lineList2);
        if (isIntersect) {
            return true;
        }
        //如果不相交判断是否包含-由于没有相交线段只要存在点在多边形内就说明包含
        return isPolygonInPolygon(locationList, locationList2);
    }

    public static boolean isPolygonInPolygon(List<Location> locationList, List<Location> locationList2) {
        //判断第一个多边形是否在第二个多边形内
        for (Location location : locationList) {
            boolean isPointInPolygon = isPointInPolygon(location, locationList2);
            if (isPointInPolygon) {
                return true;
            }
        }
        //判断第二个多边形是否在第一个多边形内
        for (Location location : locationList2) {
            boolean isPointInPolygon = isPointInPolygon(location, locationList);
            if (isPointInPolygon) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPointInPolygon(Location location, List<Location> locationList2) {
        //点是否在多边形内
        GeneralPath path = new GeneralPath();
        //设定多边形起始点
        path.moveTo(locationList2.get(0).getLongitude(), locationList2.get(0).getLatitude());
        for (Location l : locationList2) {
            path.lineTo(l.getLongitude(), l.getLatitude());
        }
        //图像完成，封闭
        path.moveTo(locationList2.get(0).getLongitude(), locationList2.get(0).getLatitude());
        //多边形结束
        path.closePath();
        return path.contains(location.getLongitude(), location.getLatitude());
    }

    public static boolean isIntersect(List<Line> lineList, List<Line> lineList2) {
        for (Line line : lineList) {
            for (Line line1 : lineList2) {
                //两条线段是否相交
                boolean isIntersect = Line2D.linesIntersect(
                        line.getStartLocation().getLongitude(), line.getStartLocation().getLatitude(),
                        line.getEndLocation().getLongitude(), line.getEndLocation().getLatitude(),
                        line1.getStartLocation().getLongitude(), line1.getStartLocation().getLatitude(),
                        line1.getEndLocation().getLongitude(), line1.getEndLocation().getLatitude());
                if (isIntersect) {
                    return true;
                }
            }
        }
        return false;
    }

    public static List<Line> getLines(List<Location> locationList) {
        List<Line> lineList = new ArrayList<>();
        for (int i = 0; i < locationList.size(); i++) {
            if (i < locationList.size() - 1) {
                Location l = locationList.get(i);
                Location l2 = locationList.get(i + 1);
                Line line = new Line(l, l2);
                lineList.add(line);
            } else {
                Location l = locationList.get(i);
                Location l2 = locationList.get(0);
                Line line = new Line(l, l2);
                lineList.add(line);
            }
        }
        return lineList;
    }
}
