 package com.ht.cloud.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.gdal.gdal.Band;
import org.gdal.gdal.Dataset;
import org.gdal.gdal.Driver;
import org.gdal.gdal.gdal;
import org.gdal.gdalconst.gdalconst;
import org.opencv.calib3d.Calib3d;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.DMatch;
import org.opencv.core.KeyPoint;
import org.opencv.core.Mat;
import org.opencv.core.MatOfDMatch;
import org.opencv.core.MatOfKeyPoint;
import org.opencv.core.MatOfPoint;
import org.opencv.core.Point;
import org.opencv.core.Size;
import org.opencv.features2d.DescriptorMatcher;
import org.opencv.features2d.SIFT;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;

import com.ht.cloud.utils.DateUtil;

import cn.hutool.core.date.TimeInterval;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Cv213 {
    
    static int win_w = 2000,win_h = 5000,stripe_height = 1000,
        stripe_extension = 200,block_overlap=200;
    
    static Driver oDriver;
    
    static Map<String,String> affineMap = new HashMap<>();
    
    
    public static void main(String[] args) {
        affineMap.put("7A","1.00193231, -0.00232934, 4.58292087&-0.00256728, 0.99660128, -194.05896920");
        affineMap.put("7A_R","0.99986650, 0.00001233, -197.34682133&-0.00139555, 0.99991130, -200.16081630");
        affineMap.put("8A","0.99996724, -0.00006594, 5.61006726&-0.00368236, 1.00041065, -192.14099750");
        affineMap.put("8A_R","0.99992004, -0.00012491, -194.50511167&-0.00277463, 1.00038124, -200.69383200");

        affineMap.put("7B","0.99986682, -0.00006134, 2.92200450&0.00119573, 0.99992134, -202.62304167");
        affineMap.put("7B_R","0.99985548, 0.00002351, -197.46620967&0.00159396, 1.00001836, -200.00802000");
        affineMap.put("8B","0.99992004, -0.00012491, -194.50511167&-0.00277463, 1.00038124, -200.69383200");
        affineMap.put("8B_R","0.99989487, 0.00011195, -194.88008483&0.00318138, 0.99974777, -199.85238283");
        
        //       double[][] t1= {{2,3},{1,4}};
//        double[][] t2= {{1,2},{3,4}};
//        System.out.println(JacksonUtil.toJsonString(getArrayByRows(t2, 1, 2)));
//        System.out.println(JacksonUtil.toJsonString(addDataToArrayCols(t1, t2)));
//        System.out.println(JacksonUtil.toJsonString(addDataToArrayRows(t1, t2)));
        ing("7A");
    }
    
    private static Mat addMat(String bandKey) {
        Mat ety = new Mat(new Size(3, 2), CvType.CV_32F);
        String[] strs = affineMap.get(bandKey).split("&");
        for (int index = 0; index < strs.length; index++) {
            String[] data = strs[index].split(",");
            double [] matData = new double[data.length];
            for (int dIndex = 0; dIndex < data.length; dIndex++) {
                matData[dIndex] = Double.valueOf(data[dIndex]);
            }
            ety.put(index,0,matData);
        }
        System.out.println(ety.dump());
        return ety;
    };
    
    public static void ing(String bandKey) {
        gdal.AllRegister();
        gdal.SetConfigOption("GDAL_FILENAME_IS_UTF8","YES");       
        oDriver = gdal.GetDriverByName( "GTiff");
        if (oDriver == null) {
            log.error(" GTiff驱动不可用！");
            return;
        }
        System.loadLibrary(Core.NATIVE_LIBRARY_NAME);
        log.info(Core.VERSION);
        
        List<Mat> imgMatList = new ArrayList<>();
        List<Mat> resampledMatList1 = new ArrayList<>(),resampledMatList2 = new ArrayList<>();
        
        String srcName = "G:\\share\\XMU_2021_06_14_11_35_46_ZW_Img\\XMU_MSS_20210613_163321_L0\\XMU_MSS1_20210613_163321_001_L0\\XMU_MSS1_20210613_163321_001_L0_B02.tif"; //基础图 
        String tarName = "G:\\share\\XMU_2021_06_14_11_35_46_ZW_Img\\XMU_MSS_20210613_163321_L0\\XMU_MSS1_20210613_163321_001_L0\\XMU_MSS1_20210613_163321_001_L0_B07.tif"; //匹配图 
       
        boolean needResize = true;
        MatVo srcMatVo = showDataMat(srcName);
        MatVo tarMatVo = showDataMat(tarName);
        if(needResize) {
            Mat reMat = new Mat();
            Imgproc.resize(srcMatVo.getMat(), reMat, new Size(srcMatVo.getMat().cols()/2, srcMatVo.getMat().rows()/2));
            srcMatVo.setMat(reMat);
            srcMatVo.setPath(srcName.replaceAll(".tif", "re_.tif"));
            reCalcMatVo(srcMatVo);
        }
        //判断是全局拉伸就可以了还是需要分条带拉伸，阈值100
        linearStretchWithData(srcMatVo,srcMatVo.getMatData(), 1, 255, 0.2,true);
        showImageByArray(srcMatVo.getLineData(), 2);
        
        linearStretchWithData(tarMatVo,tarMatVo.getMatData(), 1, 255, 0.2,true);
        showImageByArray(tarMatVo.getLineData(), 1);
        
        boolean isStripeStretch = false;
        if(srcMatVo.getMax()-srcMatVo.getMin() > 100 
            || tarMatVo.getMax()- tarMatVo.getMin() > 100 ) {
            log.info("全局拉伸");
            isStripeStretch = true;
        }
        //制作查找匹配特征点
//      Mat tarMat = getMatByCalc(tarMatVo.getLineData()),srcMat = getMatByCalc(srcMatVo.getLineData());
        KpsDetailInfo kpsDtlInfo =  flannSurfAutoth(getMatByCalc(tarMatVo.getLineData()),getMatByCalc(srcMatVo.getLineData()));
        double sumX = 0.00,sumY = 0.00;
        for (int index = 0; index < kpsDtlInfo.getGoodMatchesList().size(); index++) {
            sumX += (kpsDtlInfo.getTarPointList().get(index).x - kpsDtlInfo.getSrcPointList().get(index).x);
            sumY += (kpsDtlInfo.getTarPointList().get(index).y - kpsDtlInfo.getSrcPointList().get(index).y);
        }
        
        int cenX = (int)(sumX/kpsDtlInfo.getGoodMatchesList().size()),cenY = (int)(sumY/kpsDtlInfo.getGoodMatchesList().size());
        log.info("cenX {} cenY {} ",cenX,cenY);
        
        int min_height = tarMatVo.getMat().rows() < srcMatVo.getMat().rows() ? tarMatVo.getMat().rows():srcMatVo.getMat().rows();
        int blocks = min_height / stripe_height;
        List<Mat> calcMatList1 = new ArrayList<>(),calcMatList2 = new ArrayList<>();
        
        //下面查找的都是线下变换后的数据
        for (int bIndex = 0; bIndex < blocks; bIndex++) {
            int gb_resample_start_y = bIndex * stripe_height - stripe_extension + cenY;
            int gb_resample_end_y = bIndex * stripe_height + stripe_height + stripe_extension + cenY;
            if(gb_resample_start_y < 0) {
                gb_resample_start_y = 0;
            }
            if(gb_resample_end_y > min_height) {
                gb_resample_end_y = min_height;
                //有时会出现这种情况，如1000,2000，各加1500变成2500,3500，但图像为2200，所以3500超过2200，变为2200
                //这样就会出现2500-2200这样的情况，从而导致打开图像失败
                if (gb_resample_start_y > gb_resample_end_y)
                    gb_resample_start_y = min_height - stripe_height - 2 * stripe_extension;
            }
            double [][] band_b =  null;
            if(gb_resample_start_y != 0) {
                band_b = getArrayByRows(tarMatVo.getLineData(), gb_resample_start_y, gb_resample_end_y);
            }else {
                int bandH = stripe_height + 2 * stripe_extension;
                band_b = new double [bandH][tarMatVo.getMat().cols()];
                int row_start = bandH + gb_resample_start_y - gb_resample_end_y;
                band_b = getArrayByRows(band_b, 0,row_start);
                double [][] band_tmp = getArrayByRows(tarMatVo.getLineData(), gb_resample_start_y, gb_resample_end_y);
                band_b = mergeArray(band_b, band_tmp);
            }
            double [][] band_g = getArrayByRows(srcMatVo.getLineData(), bIndex * stripe_height, bIndex * stripe_height + stripe_height);
           
            //将条带分成左右两块，重叠区域为200像素
            double [][] band_b_part1 = getArrayByCols(band_b,0, (band_b[0].length / 2) + block_overlap);
            double [][] band_b_part2 = getArrayByCols(band_b,(band_b[0].length / 2 - block_overlap),band_b[0].length);
            double [][] band_g_part1 = getArrayByCols(band_g,0, (band_g[0].length / 2));
            double [][] band_g_part2 = getArrayByCols(band_g, (band_g[0].length / 2), band_g[0].length);
            //resiz mat
            double [][] band_g_resample = getArrayByRows(srcMatVo.getLineData(), bIndex * stripe_height, bIndex * stripe_height + stripe_height);
            //#用于判断基准影像是否为空，对应于当基准影像的黑色部分超过条带高度时，会引发重采异常，导致多复制影像
            int rescount = countNonzero(band_g_resample);
            if(rescount / ( band_g_resample.length * band_g_resample[0].length) < 0.2) {
                log.info("base image is empty. continue");
                Mat addG =  new Mat(new Size(stripe_height, tarMatVo.getMat().cols()/2), CvType.CV_16U);
                Mat addB =  new Mat(new Size(stripe_height, tarMatVo.getMat().cols() - tarMatVo.getMat().cols() /2), CvType.CV_16U);
                resampledMatList1.add(addG);
                resampledMatList2.add(addB);
                imgMatList.add(new Mat(new Size(stripe_height, tarMatVo.getMat().cols()), CvType.CV_16U));
                continue;
            }
            //拉升采样
            log.info("part 1:");
            alignBandsTIFCloud(calcMatList1, isStripeStretch, band_g_part1, band_b_part1);
            log.info("part 2:");
            alignBandsTIFCloud(calcMatList2, isStripeStretch, band_g_part2, band_b_part2);
        }
        
        //取匹配点最多的MAT，如果不满足10个，就直接替换掉预先设置的
         int index1 = getMaxPointIndex(calcMatList1),
             index2 = getMaxPointIndex(calcMatList2);
         if(calcMatList1.get(index1).total() < 10) {
             //#############如果不满足，就直接替换掉预先设置的
             calcMatList1.set(index1, addMat(bandKey));
         }
         if (calcMatList2.get(index2).total() < 10) {
             calcMatList2.set(index2, addMat(bandKey+"_R"));
         }
         
         //填补不同块的匹配点
         for (int bIndex = 0; bIndex < blocks; bIndex++) {
             if(calcMatList1.get(bIndex).total() < 50) {
                 //#############如果不满足，就直接替换掉最多的点
                 calcMatList1.set(bIndex,  calcMatList1.get(index1));
             }
             if (calcMatList2.get(bIndex).total() < 50) {
                 calcMatList2.set(bIndex, calcMatList2.get(index2));
             }
         }
         
         //匹配点插值处理
         for (int bIndex = 0; bIndex < blocks; bIndex++) {
             if(Math.abs(calcMatList1.get(bIndex).get(0, 0)[0] -1.0 ) > 0.05
                 || Math.abs(calcMatList1.get(bIndex).get(1, 1)[0] -1.0 ) < 0.05) {
                 calcMatList1.set(bIndex, addMat(bandKey));
             }
             if(Math.abs(calcMatList2.get(bIndex).get(0, 0)[0] -1.0 ) > 0.05
                 || Math.abs(calcMatList2.get(bIndex).get(1, 1)[0] -1.0 ) < 0.05) {
                 //#############如果不满足，就直接替换掉最多的点
                 calcMatList2.set(bIndex, addMat(bandKey+"_R"));
             }
         }
         //非拉升特征点匹配计算
         for (int bIndex = 0; bIndex < blocks; bIndex++) {
             int gb_resample_start_y = bIndex * stripe_height - stripe_extension + cenY;
             int gb_resample_end_y = bIndex * stripe_height + stripe_height + stripe_extension + cenY;
             if(gb_resample_start_y < 0) {
                 gb_resample_start_y = 0;
             }
             if(gb_resample_end_y > min_height) {
                 gb_resample_end_y = min_height;
                 //有时会出现这种情况，如1000,2000，各加1500变成2500,3500，但图像为2200，所以3500超过2200，变为2200
                 //这样就会出现2500-2200这样的情况，从而导致打开图像失败
                 if (gb_resample_start_y > gb_resample_end_y)
                     gb_resample_start_y = min_height - stripe_height - 2 * stripe_extension;
             }
             double [][] band_b =  null;
             if(gb_resample_start_y != 0) {
                 band_b = getArrayByRows(tarMatVo.getMatData(), gb_resample_start_y, gb_resample_end_y);
             }else {
                 int bandH = stripe_height + 2 * stripe_extension;
                 band_b = new double [bandH][tarMatVo.getMat().cols()];
                 int row_start = bandH + gb_resample_start_y - gb_resample_end_y;
                 band_b = getArrayByRows(band_b, 0,row_start);
                 double [][] band_tmp = getArrayByRows(tarMatVo.getMatData(), gb_resample_start_y, gb_resample_end_y);
                 band_b = mergeArray(band_b, band_tmp);
             }
             double [][] band_g = getArrayByRows(srcMatVo.getMatData(), bIndex * stripe_height, bIndex * stripe_height + stripe_height);
            
             //将条带分成左右两块，重叠区域为200像素
             double [][] band_b_part1 = getArrayByCols(band_b,0, (band_b[0].length / 2) + block_overlap);
             double [][] band_b_part2 = getArrayByCols(band_b,(band_b[0].length / 2 - block_overlap),band_b[0].length);
             double [][] band_g_part1 = getArrayByCols(band_g,0, (band_g[0].length / 2));
             double [][] band_g_part2 = getArrayByCols(band_g, (band_g[0].length / 2), band_g[0].length);
            
             //获取再拉升条带上的矩阵
            Mat affineMat1 = calcMatList1.get(bIndex),affRetMat1 = new Mat();
            Imgproc.warpAffine(getMatByArray(band_b_part1,CvType.CV_16U), affineMat1, affRetMat1, new Size(band_g_part1.length, band_g_part1[0].length));
            resampledMatList1.add(affRetMat1);
            
            Mat affineMat2 = calcMatList2.get(bIndex),affRetMat2 = new Mat();
            Imgproc.warpAffine(getMatByArray(band_b_part2,CvType.CV_16U), affineMat2, affRetMat2, new Size(band_g_part1.length, band_g_part2[0].length));
            resampledMatList2.add(affRetMat2);
         }
         // # 剩余部分处理，保证重采后的图与原图大小相同
        int subHeight =  srcMatVo.getMat().rows()- stripe_height * blocks;
        if(subHeight < 0) {
            log.info("补图。。。。");
            Mat addG =  new Mat(new Size(subHeight, srcMatVo.getMat().cols()/2), CvType.CV_16U);
            Mat addB =  new Mat(new Size(subHeight, srcMatVo.getMat().cols() - srcMatVo.getMat().cols()/2), CvType.CV_16U);
            resampledMatList1.add(addG);
            resampledMatList2.add(addB);
            imgMatList.add(new Mat(new Size(subHeight, srcMatVo.getMat().cols()), CvType.CV_16U));
        }
        
        //合并采样后的矩阵
        double[][] imgOut = addDataToArrayCols(getArrayByMat(resampledMatList1.get(0)), getArrayByMat(resampledMatList1.get(0)));
        for (int index = 1; index < resampledMatList1.size(); index++) {
            imgOut = addDataToArrayRows(imgOut, addDataToArrayCols(getArrayByMat(resampledMatList1.get(0)), getArrayByMat(resampledMatList1.get(0))));
        }
        double[][] outJpg = linearStretchWithData(null, imgOut, 0, 255, 0.02, false);
        Mat outMat = getMatByArray(outJpg,CvType.CV_32F);
        Imgcodecs.imwrite("F://outMat.jpg",outMat);
        writeTiff("F://outMat.tif",imgOut);
    }
    
    private static void writeTiff(String path, double[][] imgOut) {
        int h = imgOut.length, w = imgOut[0].length;
        Dataset dataset =  oDriver.Create("path",w, h, 1, gdalconst.GDT_Int16);
        Band band = dataset.GetRasterBand(1);// 波段 (色彩)
           for (int index = 0; index < imgOut.length; index++) {
            band.WriteRaster(0, index,w, 1,imgOut[index]);   
        }
        dataset.delete();
    }

    private static int getMaxPointIndex(List<Mat> calcMatList) {
        long max = 0;
        int cIndex = 0;
        for (int index = 0; index < calcMatList.size(); index++) {
            Mat mat = calcMatList.get(index);
            if(mat.total() > max) {
                cIndex=index;
                max = mat.total();
            }
        }
        return cIndex;
    }
    
    private static void alignBandsTIFCloud(List<Mat> calcMatList,boolean isStripeStretch,double [][] band_g_part1,double [][] band_b_part1) {
        KpsDetailInfo kspInfo = null;
        if(isStripeStretch) {
            kspInfo =  alignRobust2BandsTIFWithStretchCloud(band_g_part1, band_b_part1);
        }else {
            kspInfo =  alignRobust2BandsTIFCloud(band_g_part1, band_b_part1);
        }
        if(kspInfo.getTarPointList().size() > 10) {
            int p1Size = kspInfo.getSrcPointList().size(),p2Size = kspInfo.getTarPointList().size();
            MatOfPoint t1Mat = new MatOfPoint(kspInfo.getSrcPointList().stream().toArray(str -> new Point[p1Size])),
                       t2Mat = new MatOfPoint(kspInfo.getTarPointList().stream().toArray(str -> new Point[p2Size]));
            calcMatList.add(Calib3d.estimateAffine2D(t2Mat,t1Mat));
        }else {
            calcMatList.add(new MatOfPoint());
        }
    }
    
    private static KpsDetailInfo alignRobust2BandsTIFCloud(double [][] band_b,double [][] band_g) {
        Mat mat1 =  getMatByArray(band_g,CvType.CV_8U),mat2 = getMatByArray(band_b,CvType.CV_8U);
        return flannSurfAutoth(mat1, mat2);
    }

    private static KpsDetailInfo alignRobust2BandsTIFWithStretchCloud(double [][] band_b,double [][] band_g) {
        //G 基础图
        band_g = linearStretchWithDataIng(null, band_g, 1, 255, 0.02, false);
        band_b = linearStretchWithDataIng(null, band_b, 1, 255, 0.02, false);
        Mat mat1 =  getMatByArray(band_g,CvType.CV_8U),mat2 = getMatByArray(band_b,CvType.CV_8U);
        return flannSurfAutoth(mat1, mat2);
    }
    
    
    public static KpsDetailInfo flannSurfAutoth(Mat tarMat,Mat srcMat) {
        int surf_th =1500, surf_th_d=250, kps_min = 10, kps_max =10000;
        KpsInfo tarKps = getProperSiftKps(tarMat, surf_th, surf_th_d, kps_min, kps_max);
        KpsInfo srcKps = getProperSiftKps(srcMat, surf_th, surf_th_d, kps_min, kps_max);
        
        List<MatOfDMatch> matches = new LinkedList<>();
        DescriptorMatcher descriptorMatcher = DescriptorMatcher.create(DescriptorMatcher.FLANNBASED);
       
        descriptorMatcher.knnMatch(srcKps.getDescriptors(),tarKps.getDescriptors(),  matches, 2);
        log.info("寻找最佳匹配,计算匹配结果");
        KpsDetailInfo kpsDtl = new KpsDetailInfo();
        List<KeyPoint> tarPointList = tarKps.getKeyPoint().toList();
        List<KeyPoint> srcPointList = srcKps.getKeyPoint().toList();
        
        for (MatOfDMatch match : matches) {
            DMatch[] dmatcharray = match.toArray();
            DMatch m1 = dmatcharray[0];
            DMatch m2 = dmatcharray[1];
            if (m1.distance <= m2.distance * 0.5) {
              kpsDtl.getGoodMatchesList().add(m1);
              kpsDtl.getSrcPointList().add(srcPointList.get(m1.queryIdx).pt);
              kpsDtl.getTarPointList().add(tarPointList.get(m1.trainIdx).pt);
            }
        }
        return kpsDtl;
    }
    
    public static KpsInfo getProperSiftKps(Mat mat ,int surf_th ,int surf_th_d,int kps_min ,int kps_max) {
        //即当detector 又当Detector
        SIFT sift = SIFT.create(surf_th);
        MatOfKeyPoint keyPoint = new MatOfKeyPoint();
        Mat descriptors = new Mat(),mark = new Mat();
        sift.detectAndCompute(mat, mark, keyPoint, descriptors);
        log.info("图像特征描述矩阵大小{}，特征向量个数：{}，维数：{}",descriptors.size(),descriptors.rows(),descriptors.cols());
        if(keyPoint.total() > kps_max) {
            return getProperSiftKps(mat, surf_th+surf_th_d, surf_th_d, kps_min, kps_max);
        }else if(keyPoint.total() < kps_min) {
            surf_th -= surf_th_d;
            if(surf_th < surf_th_d) {
                return getProperSiftKps(mat, surf_th_d, surf_th_d, kps_min, kps_max);
            }
            return getProperSiftKps(mat, surf_th, surf_th_d, kps_min, kps_max);
        }
        return new KpsInfo(keyPoint,descriptors);
    }
    
    
    private static void  showImageByArray(double[][] data,int count) {
        Mat reMat = getMatByArray(data,CvType.CV_32F);
        Imgcodecs.imwrite("F:\\putMatByArray"+count+".jpg",reMat);
    }
    
    private static Mat getMatByCalc(double[][] data) {
        int h = data.length,w = data[0].length;
        int sh = h/2 - win_h/2 , eh = h/2 + win_h/2,
            sw = w/2 - win_w/2, ew = w/2 + win_w/2;
        int calcH = sh < 0 ? h+sh : sh, calcW = sw < 0 ? win_w+sw : sw;
        eh = eh > h ? h:eh;
        Mat reMat = new Mat(eh-calcH, ew-sw ,CvType.CV_8U);
        log.info("getMatByCalc :W{},H{}",reMat.cols(),reMat.rows());
        int aYi = 0,aXi = 0;
        for (int yIndex = calcH; yIndex < eh; yIndex++) {
            aXi=0;
            for (int xIndex = calcW; xIndex < ew; xIndex++) {
                try {
                    reMat.put(aYi, aXi, data[yIndex][xIndex]);
                } catch (Exception e) {
                   log.info(e.getMessage(),e);
                }
                aXi++;
            }
            aYi++;
        }
        return reMat;
    }
    
    private static Mat getMatByArray(double[][] data,int type) {
        int h = data.length,w = data[0].length;
        Mat reMat = new Mat(h, w ,type);
        log.info("getMatByArrayXXX :W{},H{}",reMat.cols(),reMat.rows());
        for (int yIndex = 0; yIndex < h; yIndex++) {
            try {
                reMat.put(yIndex, 0, data[yIndex]);
            } catch (Exception e) {
                log.info(e.getMessage(), e);
            }
//            for (int xIndex = 0; xIndex < w; xIndex++) {
//                try {
//                    reMat.put(yIndex, xIndex, data[yIndex][xIndex]);
//                } catch (Exception e) {
//                   log.info(e.getMessage(),e);
//                }
//            }
        }
        return reMat;
    }
    
    private static double [][] mergeArray(double[][] src,double[][] tar) {
        int srcH = src.length,srcW = src[0].length,
            tarH = tar.length,tarW = tar[0].length;
        double [][] ret =  new double [srcH+tarH][srcW>tarW?srcW:tarW];
        for (int yIndex = 0; yIndex < srcH; yIndex++) {
            for (int xIndex = 0; xIndex < srcW; xIndex++) {
                try {
                    ret[yIndex][xIndex] =  src[yIndex][xIndex];
                } catch (Exception e) {
                   log.info(e.getMessage(),e);
                }
            }
        }
        for (int yIndex = 0; yIndex < tarH; yIndex++) {
            for (int xIndex = 0; xIndex < tarW; xIndex++) {
                try {
                    ret[yIndex+srcH][xIndex] =  tar[yIndex][xIndex];
                } catch (Exception e) {
                   log.info(e.getMessage(),e);
                }
            }
        }
        return ret;
    }
    
    
    private static double[][] getArrayByRows(double[][] data,int start ,int end) {
        double[][] ret = new double[end-start][data[0].length];
        int w = data[0].length;
        int aYi = 0;
        for (int yIndex = start; yIndex < end; yIndex++) {
            for (int xIndex = 0; xIndex < w; xIndex++) {
                try {
                    ret[aYi][xIndex] =  data[yIndex][xIndex];
                } catch (Exception e) {
                   log.info(e.getMessage(),e);
                }
            }
            aYi++;
        }
        return ret;
    }
    
    private static double[][] getArrayByMat(Mat mat) {
        double[][] ret = new double[mat.rows()][mat.cols()];
        double[] buf = new double[mat.cols()];
        for (int yIndex = 0; yIndex < ret.length; yIndex++) {
            mat.get(yIndex, 0,buf);
            ret[yIndex] = buf;
            buf = new double[mat.cols()];
        }
        return ret;
    }
    
    
    private static double[][] addDataToArrayRows(double[][] src,double[][] tar) {
       if(src.length != tar.length) {
           log.info("addDataToArrayRows length 出现问题 {}  ！= {}",src.length , tar.length);
           return null;
       }
       int length =src[0].length+tar[0].length;
        double[][] ret = new double[src.length][length];
        for (int index = 0; index < src.length; index++) {
            double[] data= new double[length];
            System.arraycopy(src[index], 0, data, 0, src[0].length);
            System.arraycopy(tar[index], 0, data, src[0].length, tar[0].length);
            ret[index] = data;
        }
        return ret;
    }
    
    private static double[][] addDataToArrayCols(double[][] src, double[][] tar) {
        if (src[0].length != tar[0].length) {
            log.info("addDataToArrayCols length 出现问题 {}  ！= {}", src.length, tar.length);
            return null;
        }
        int length = src.length + tar.length;
        double[][] ret = new double[length][src.length];
        for (int index = 0; index < src.length; index++) {
            ret[index] = src[index];
        }
        for (int index = 0; index < tar.length; index++) {
            ret[index + src.length] = tar[index];
        }
        return ret;
    }
    
    /**
     * 是用于统计数组中非零元素的个数
     * @param data
     * @return
     */
    
    private static int countNonzero(double[][] data) {
        int h = data.length,w = data[0].length;
        int count = 0;
        for (int yIndex = 0; yIndex < h; yIndex++) {
            for (int xIndex = 0; xIndex < w; xIndex++) {
                if( data[yIndex][xIndex] > 0) {
                    count ++;
                }
            }
        }
        return count;
    }
    
    
    private static double[][] getArrayByCols(double[][] data,int start ,int end) {
        double[][] ret = new double[data.length][end-start];
        int h = data.length;
        int aYi = 0;
        for (int yIndex = 0; yIndex < h; yIndex++) {
            for (int xIndex = start; xIndex < end; xIndex++) {
                try {
                    ret[aYi][xIndex-start] =  data[yIndex][xIndex];
                } catch (Exception e) {
                   log.info(e.getMessage(),e);
                }
            }
            aYi++;
        }
        return ret;
    }
    
    public static double[][] linearStretchWithData(MatVo matVo,double[][] matData,double new_min,double new_max,double ratio,boolean needCheck) {
        double mCalc = matVo.getMax() - matVo.getMin() + 0.01;
        log.info("matPath:{} val:{} ",matVo.getPath(),matData[0][1]);
        matData = minus(matData, matVo.getMin());
        log.info("matPath:{} val:{} ",matVo.getPath(),matData[0][1]);
        matData = div(matData, mCalc);
        log.info("matPath:{} val:{} ",matVo.getPath(),matData[0][1]);
        matData = mul(matData, 255);
        log.info("matPath:{} val:{} ",matVo.getPath(),matData[0][1]);
        matData = leWhere(matData, 1, 128);
        log.info("matPath:{} val:{} ",matVo.getPath(),matData[0][1]);
        return linearStretchWithDataIng(matVo, matData, new_min, new_max, ratio, needCheck);
    }
    
    
    public static double[][] linearStretchWithDataIng(MatVo matVo,double[][] matData,double new_min,double new_max,double ratio,boolean needCheck) {
        double[] gray = histogramCalc(matData, ratio);
        double min_gray = gray[0],max_gray = gray[1];
        if(needCheck) {
            if(min_gray > 1) {
                min_gray-=1;
            }
            if(min_gray < 255) {
                max_gray+=1;
            }
        }
        double[][] data1 = leWhere(matData, min_gray, min_gray);
        double[][] data2 = geWhere(data1, max_gray, max_gray);
        double calc = (new_max - new_min) / (max_gray - min_gray);
        double[][] data3 = minus(data2, min_gray);
        data3 = mul(data2, calc);
        data3 = add(data2, new_min);
        log.info("=>linear stretch:");
        if(null != matVo) {
            /* 去除小数点*/
            int m = data3.length,n = data3[0].length;
            double[][] retData = new double[m][n];
            for (int i = 0; i < m; i++) {
                for (int j = 0; j < n; j++) {
                    retData[i][j] = (int)matData[i][j];
                }
             }
            log.info("old min = {},old max = {} new min = {},new max = {}",matVo.getMin(),matVo.getMax(),min_gray,max_gray);
            matVo.setLineData(retData);
            matVo.setMin(min_gray);
            matVo.setMax(max_gray);
            return retData;
        }
        return data3;
    }
    
    public static double[] histogramCalc(double[][] data,double ratio) {
        int min_gray = 0 ,max_gray = 0;
        int[] bins = new int[256], hist = new int[256];
        double[] gray = new double[2];
        
        for (int index = 0; index < bins.length; index++) {
            bins[index] = index;
        }
        int m = data.length,n = data[0].length;
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                int calcIndex =  (int)data[i][j];
                hist[calcIndex] = hist[calcIndex]+1;
            }
         }
        int minIndex = (int)(ratio * m * n),maxIndex = (int)((1 - ratio) * m*n),sum = 0;
        for (int i = 0; i < hist.length; i++) {
            sum +=  hist[i];
            if(sum > minIndex) {
                min_gray = i;
                break;
            }    
         }
        sum = 0;
        for (int i = 0; i < hist.length; i++) {
            sum +=  hist[i];
            if(sum > maxIndex) {
                max_gray = i;
                break;
            }    
         }
        gray[0]=min_gray;
        gray[1]=max_gray;
        return gray;
    }
    
    public static double[][]  minus (double[][] data,double num) {
        int m = data.length,n = data[0].length;
        double[][] c =  new double[m][n];
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
              c[i][j] = data[i][j] - num;
           }
        }
        return c;
     }
    
    public static double[][]  div (double[][] data,double num) {
        int m = data.length,n = data[0].length;
        double[][] c =  new double[m][n];
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
              c[i][j] = data[i][j] / num;
           }
        }
        return c;
     }
    
    public static double[][]  mul (double[][] data,double num) {
        int m = data.length,n = data[0].length;
        double[][] c =  new double[m][n];
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
              c[i][j] = data[i][j] * num;
           }
        }
        return c;
     }
    
    public static double[][]  add (double[][] data,double num) {
        int m = data.length,n = data[0].length;
        double[][] c =  new double[m][n];
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
              c[i][j] = data[i][j] + num;
           }
        }
        return c;
     }
    
    public static  double[][]  leWhere (double[][] data,double checkNum,double num) {
        int m = data.length,n = data[0].length;
        double[][] c =  new double[m][n];
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
               c[i][j] = data[i][j] < checkNum ? num : data[i][j];
           }
        }
        return c;
     }
    
    public static  double[][]  geWhere (double[][] data,double checkNum,double num) {
        int m = data.length,n = data[0].length;
        double[][] c =  new double[m][n];
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
               c[i][j] = data[i][j] > checkNum ? num : data[i][j];
           }
        }
        return c;
     }
    
    private static MatVo showDataMat(String path) {
        MatVo matVo = new MatVo(path,2056);
        Dataset dataset =  gdal.Open(path, gdalconst.GA_ReadOnly);
        Band band = dataset.GetRasterBand(1);
        int cW = band.getXSize(), cH = band.getYSize();
        Mat srcMat = new Mat(cH, cW,CvType.CV_16U);
        double[][] retArray = new double[band.getYSize()][band.getXSize()];
        for (int yIndex = 0; yIndex < band.getYSize(); yIndex++) {
            double buf[] = new double[band.getXSize()];
            band.ReadRaster(0, yIndex, band.getXSize(), 1, buf);
            for (int xIndex = 0; xIndex < band.getXSize(); xIndex++) {
                double val = buf[xIndex];
                if(val > matVo.getMax()) {
                    matVo.setMax(val);
                }else if(val < matVo.getMin()) {
                    matVo.setMin(val);
                }
                retArray[yIndex][xIndex] = val;
                srcMat.put(yIndex, xIndex, val);
            }
        }
        matVo.setMatData(retArray);
        matVo.setMat(srcMat);
        log.info("showDataMat max{},min{}",matVo.getMax(),matVo.getMin());
        return matVo;
    }
    
    private static void reCalcMatVo(MatVo matVo) {
        Mat reMat = matVo.getMat();
        log.info("W{},H{}",reMat.cols(),reMat.rows());
        TimeInterval timer = DateUtil.timer();
        double[][] retArray = new double[reMat.rows()][reMat.cols()];
        for (int yIndex = 0; yIndex < reMat.rows(); yIndex++) {
            for (int xIndex = 0; xIndex < reMat.cols(); xIndex++) {
                double val = reMat.get(yIndex, xIndex)[0];
                if(val > matVo.getMax()) {
                    matVo.setMax(val);
                }else if(val < matVo.getMin()) {
                    matVo.setMin(val);
                    
                }
                retArray[yIndex][xIndex] = val;
            }
        }
        matVo.setMatData(retArray);
        log.info("reCalcMatVo max{},min{}",matVo.getMax(),matVo.getMin());
        log.info("getMatArray finsh,耗时 {}ms....",timer.interval());
    }

}
