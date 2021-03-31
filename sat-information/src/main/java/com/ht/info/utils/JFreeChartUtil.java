package com.ht.info.utils;

import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.StandardChartTheme;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.time.Second;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;
import org.jfree.data.xy.XYDataset;

import com.ht.cloud.utils.DateUtil;
import com.ht.info.vo.TimeSeriesChartData;

/**
 * Created by ds on 14-7-11.
 * 创建一个横坐标为时间的图标
 */
public class JFreeChartUtil {

    /**
     * 设置工厂创建的图表样式
     * 此设置主要解决中文乱码问题
     */
    private static void setCNTheme() {
        //创建主题样式
        StandardChartTheme standardChartTheme = new StandardChartTheme("CN");
        //设置标题字体
        standardChartTheme.setExtraLargeFont(new Font("隶书", Font.BOLD, 20));
        //设置图例的字体
        standardChartTheme.setRegularFont(new Font("宋书", Font.PLAIN, 15));
        //设置轴向的字体
        standardChartTheme.setLargeFont(new Font("宋书", Font.PLAIN, 15));
        //设置画布背景为白色
        standardChartTheme.setPlotBackgroundPaint(Color.WHITE);
        //设置网格竖线颜色为红色
        standardChartTheme.setDomainGridlinePaint(Color.LIGHT_GRAY);
        //设置网格横线颜色为红色
        standardChartTheme.setRangeGridlinePaint(Color.LIGHT_GRAY);
        //设置曲线图与XY轴的距离
        standardChartTheme.setAxisOffset(new RectangleInsets(0d, 0d, 0d, 0d));
        //应用主题样式
        ChartFactory.setChartTheme(standardChartTheme);
    }

    /**
     * 创建一个横坐标为时间，只有一个序列的折线图
     *
     * @param title      图形的title
     * @param yLabel     Y轴的标签
     * @param seriesName 序列的名称（用于图例显示）
     * @param list       数据集合（object[]数据中第一个参数为时间（String或者是date），第二参数为具体数据
     * @return
     */
    public static JFreeChart createTimeSeriesChart(String title, String yLabel, String seriesName, List<TimeSeriesChartData> list) {
        //设置画布的默认主题
        setCNTheme();
        //创建图形线
        XYDataset dataset = createDataset(seriesName, list);
        //创建图形
        return createTimeChart(title, yLabel, dataset);
    }

    /**
     * 用给定数据集创建一个时间折线图
     *
     * @param title   图title  m
     * @param yLabel  Y轴标签
     * @param dataset 数据集合
     * @return <code>JFreeChart</code>
     */
    private static JFreeChart createTimeChart(String title, String yLabel, XYDataset dataset) {
        //获取X轴的标签
        String xLabel = "时间", format = "yyyy-MM-dd";
        Number t1 = dataset.getX(0, 0), t2 = dataset.getX(0, dataset.getItemCount(0) - 1);
        Date d1 = new Date(t1.longValue()), d2 = new Date(t2.longValue());
        if (DateUtil.compareByPattern(d1, d2, format) == 0) {
            xLabel += "（" + DateUtil.format(d1, format) + "）";
        } else {
            xLabel += "（" + DateUtil.format(d1, format) + "至" + DateUtil.format(d2, format) + "）";
        }
        JFreeChart freeChart = createTimeChart(title, xLabel, yLabel, dataset);
        return freeChart;
    }

    /**
     * 用给定数据集创建一个时间折线图
     *
     * @param title   图title  m
     * @param xLabel  x轴标签
     * @param yLabel  Y轴标签
     * @param dataset 数据集合
     * @return <code>JFreeChart</code>
     */
    private static JFreeChart createTimeChart(String title, String xLabel, String yLabel, XYDataset dataset) {
        JFreeChart freeChart = ChartFactory.createTimeSeriesChart(title, xLabel, yLabel, dataset);
        freeChart.setBackgroundPaint(Color.white);
        //设置X轴的时间格式
        XYPlot xyplot = freeChart.getXYPlot();
        DateAxis dateaxis = (DateAxis) xyplot.getDomainAxis();
        dateaxis.setTimeZone(TimeZone.getTimeZone("America/Los_Angeles"));
        xyplot.setDomainAxis(dateaxis);

        /* 设置是否显示数据点并且显示具体数据信息
        //设置数据样式
        XYPlot plot = freeChart.getXYPlot();
        XYLineAndShapeRenderer lineRender = (XYLineAndShapeRenderer) plot.getRenderer();
        //是否显示数据点
        lineRender.setBaseShapesVisible(true);
        //显示数据点
        XYItemRenderer itemRenderer = plot.getRenderer();
        itemRenderer.setBaseItemLabelsVisible(true);
        itemRenderer.setBasePositiveItemLabelPosition(new ItemLabelPosition(ItemLabelAnchor.OUTSIDE12, TextAnchor.BASELINE_LEFT));
        itemRenderer.setBaseItemLabelGenerator(new StandardXYItemLabelGenerator());
        plot.setRenderer(itemRenderer);*/
        return freeChart;
    }

    /**
     * 创建数据集合
     *
     * @param collection 用于装载多序列的集合
     * @param seriesName 序列名称
     * @param dataList   序列数据的集合
     * @return <code>TimeSeriesCollection</code>
     */
    private static TimeSeriesCollection createDataset(TimeSeriesCollection collection, String seriesName, List<TimeSeriesChartData> dataList) {
        if (collection == null) {
            collection = new TimeSeriesCollection();
        }

        TimeSeries timeSeries = new TimeSeries(seriesName);


        for (TimeSeriesChartData chartData : dataList) {
            Date date = chartData.getTime();
            Double data = chartData.getValue();
            if (date == null || data == null) {
                continue;
            }
            timeSeries.addOrUpdate(new Second(date), data);
        }
        collection.addSeries(timeSeries);
        return collection;
    }

    /**
     * 创建只有单个序列的数据集合
     *
     * @param seriesName 序列名称
     * @param dataList   序列数据的集合
     * @return <code>TimeSeriesCollection</code>
     */
    private static TimeSeriesCollection createDataset(String seriesName, List<TimeSeriesChartData> dataList) {
        return createDataset(null, seriesName, dataList);
    }

    /**
     *
     */
    public static void createTimeSeriesChartAndExport(List<TimeSeriesChartData> chartDataList, String title, String yLabel, String xLabel, String outputPath) {
        JFreeChart jFreeChart = JFreeChartUtil.createTimeSeriesChart(title, yLabel, xLabel, chartDataList);
        try {
            ChartUtils.saveChartAsJPEG(new File(outputPath), jFreeChart, 1207, 800);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void testExportToImg() throws IOException {
        // List<Object[]> list = new ArrayList<>();
        // Object[] objects;
        //
        // Date dateByStr = DateUtil.getDateByStr("2020-06-01 00:00:00", null);
        // Calendar calendarByDate = DateUtil.getCalendarByDate(dateByStr);
        // for (int i = 0; i < 1000; i++) {
        //     calendarByDate.add(Calendar.SECOND, 7);
        //     Date time = calendarByDate.getTime();
        //     objects = new Object[]{DateUtil.getFormattedTimeByPattern(time, null), new Random().nextDouble()};
        //     list.add(objects);
        // }
        //
        // JFreeChart jFreeChart = JFreeChartUtil.createTimeSeriesChart("测试图例1", "Y轴", "", list);
        // ChartUtils.saveChartAsJPEG(new File("D:\\test.jpeg"), jFreeChart, 1207, 500);
    }

    public static void main(String[] args) throws IOException {
        // testExportToImg();
    }
}