package com.ht.cloud.utils;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.title.TextTitle;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

import javax.swing.*;
import java.awt.*;

/**
 * @program: sat-manager-cloud
 * @description: JFreeChart工具类
 * @author: JiachengLai
 * @create: 2024-03-17
 **/
public class JFreeChartUtil {

    /**
     * 绘制图表。
     *
     * @param title      图表标题
     * @param xAxisLabel x轴标题
     * @param yAxisLabel y轴标题
     * @param series     图表数据
     */
    public static void plot(String title, String xAxisLabel, String yAxisLabel, XYSeries series) {
        plot(title, xAxisLabel, yAxisLabel, series);
    }

    /**
     * 绘制图表。
     *
     * @param title      图表标题
     * @param xAxisLabel x轴标题
     * @param yAxisLabel y轴标题
     * @param series     图表数据
     */
    public static void plot(String title, String xAxisLabel, String yAxisLabel, XYSeries... series) {
        XYSeriesCollection dataset = new XYSeriesCollection();
        for (XYSeries serie : series) {
            dataset.addSeries(serie);
        }

        JFreeChart chart = setChartFont(ChartFactory.createXYLineChart(title, xAxisLabel, yAxisLabel, dataset, PlotOrientation.VERTICAL, true, true, false));
        XYPlot plot = chart.getXYPlot();
        NumberAxis yAxis = (NumberAxis) plot.getRangeAxis();
        yAxis.setAutoRangeIncludesZero(false);

        // 设置Y轴自适应且不从0开始的代码部分
        XYPlot plotPosition = chart.getXYPlot();
        NumberAxis yAxisPosition = (NumberAxis) plotPosition.getRangeAxis();
        yAxisPosition.setAutoRangeIncludesZero(false);
        XYPlot plotVelocity = chart.getXYPlot();
        NumberAxis yAxisVelocity = (NumberAxis) plotVelocity.getRangeAxis();
        yAxisVelocity.setAutoRangeIncludesZero(false);
        XYPlot plotDsec = chart.getXYPlot();
        NumberAxis yAxisDsec = (NumberAxis) plotDsec.getRangeAxis();
        yAxisDsec.setAutoRangeIncludesZero(false);

        displayChart(title, chart);
    }

    /**
     * 解决JFreeChart图表中文显示乱码问题
     */
    private static JFreeChart setChartFont(JFreeChart chart) {
        // 创建支持中文的字体对象
        Font titleFont = new Font("微软雅黑", Font.BOLD, 22); // 图表标题字体
        Font axisFont = new Font("微软雅黑", Font.PLAIN, 12); // 轴标题字体
        Font legendFont = new Font("微软雅黑", Font.PLAIN, 12); // 图例字体

        // 设置图表标题的字体
        chart.setTitle(new TextTitle(chart.getTitle().getText(), titleFont));

        // 设置轴标题字体
        chart.getXYPlot().getDomainAxis().setLabelFont(axisFont);
        chart.getXYPlot().getRangeAxis().setLabelFont(axisFont);

        // 设置图例的字体
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(legendFont);
        }

        return chart;
    }

    /**
     * 利用JFrame显示图表。
     *
     * @param title 窗口的标题
     * @param chart 要显示的JFreeChart图表
     */
    private static void displayChart(String title, JFreeChart chart) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(title);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.getContentPane().add(new ChartPanel(chart));
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

}
