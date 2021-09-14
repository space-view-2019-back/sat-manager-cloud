 package com.ht.cloud.utils;

import java.awt.Color;
import java.awt.Font;
import java.io.File;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtilities;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.labels.StandardPieSectionLabelGenerator;
import org.jfree.chart.plot.PiePlot;
import org.jfree.data.general.DefaultPieDataset;

public class JFreeChartUtil {
     public static void main(String[] args) {
         DefaultPieDataset pds = new DefaultPieDataset();
         pds.setValue("有效帧", 100);
         pds.setValue("空帧", 200);
         pds.setValue("误码帧", 300);
     String filePath = "d:/pie.jpg";
     createPieChart(pds,123123L,filePath);
    }
     
     public static void createPieChart(DefaultPieDataset pds,Long id, String filePath) {
         try {
             // 分别是:显示图表的标题、需要提供对应图表的DateSet对象、是否显示图例、是否生成贴士以及是否生成URL链接
             JFreeChart chart = ChartFactory.createPieChart("圈次 "+id +":遥测帧质量图", pds, false, false, true);
             // 如果不使用Font,中文将显示不出来
             Font font = new Font("宋体", Font.BOLD, 12);
             // 设置图片标题的字体
             chart.getTitle().setFont(font);
             // 得到图块,准备设置标签的字体
             PiePlot plot = (PiePlot) chart.getPlot();
             // 设置标签字体
             plot.setLabelFont(font);
             plot.setStartAngle(new Float(3.14f / 2f));
             // 设置plot的前景色透明度
             plot.setForegroundAlpha(0.7f);
             // 设置plot的背景色透明度
             plot.setBackgroundAlpha(0.0f);
             plot.setSectionPaint("有效帧", new Color(Integer.parseInt("16a5a3", 16)));
             plot.setSectionPaint("空帧", new Color(Integer.parseInt("fbc78d", 16)));
             plot.setSectionPaint("误码帧", new Color(Integer.parseInt("ec6091", 16)));
             
             // {0}:key {1}:value {2}:百分比 {3}:sum
             plot.setLabelGenerator(new StandardPieSectionLabelGenerator("{0}({1}占{2})"));
             // 将内存中的图片写到本地硬盘
             ChartUtilities.saveChartAsJPEG(new File(filePath), chart, 600, 300);
         } catch (Exception e) {
             e.printStackTrace();
         }  
     }
 }