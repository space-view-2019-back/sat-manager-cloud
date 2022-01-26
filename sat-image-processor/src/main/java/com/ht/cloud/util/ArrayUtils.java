 package com.ht.cloud.util;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.util.ArrayUtil;

public class ArrayUtils extends ArrayUtil{
    
    
    public static double[][]  transArray(Double[][] d1) {
        int m = d1.length,n =d1[0].length ;
        double[][]  ret = new double[m][n];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                ret[i][j] = d1[i][j].doubleValue();
             }
        }
        return ret;
     }
    
    
    public static BigDecimal[] newArray(int size) {
        BigDecimal[] ret = new BigDecimal[size];
        for (int i = 0; i < ret.length; i++) {
            ret[i] = BigDecimal.ZERO;
        }
        return ret;
    }
    
    public static BigDecimal[][] newArray(int cols,int rows) {
        return newArray(cols, rows, BigDecimal.ZERO);
    }
    
    public static BigDecimal[][] newArray(int cols,int rows, BigDecimal defVal) {
        BigDecimal[][] ret = new BigDecimal[cols][rows];
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                ret[i][j] = defVal;
            }
         }
        return ret;
    }
    
    
    public static  double[][]  leWhere (double[][] data,double checkNum,double num) {
        int m = data.length,n = data[0].length;
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
               data[i][j] = data[i][j] < checkNum ? num : data[i][j];
           }
        }
        return data;
     }
    
    public  static double[][]  geWhere (double[][] data,double checkNum,double num) {
        int m = data.length,n = data[0].length;
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
               data[i][j] = data[i][j] > checkNum ? num : data[i][j];
           }
        }
        return data;
     }
    
    
    public static double[][]  subtract (double[][] data,double num) {
        int m = data.length,n = data[0].length;
        for (int i = 0; i < m; i++) {
           for (int j = 0; j < n; j++) {
               data[i][j] = data[i][j] - num;
           }
        }
        return data;
     }
     
     public static BigDecimal[][]  subtract (BigDecimal[][] d1,BigDecimal[] d2) {
         int m = d1.length,n =d1[0].length ;
         for (int i = 0; i < m; i++) {
             for (int j = 0; j < n; j++) {
                 d1[i][j] = d1[i][j].subtract(d2[j]);
              }
         }
         return d1;
      }
     
     public static BigDecimal[] splitListSort(List<BigDecimal[]> list,int cols) {
         BigDecimal[] ret = new BigDecimal[list.size()];
         for (int i = 0; i < ret.length; i++) {
            ret[i] =list.get(i)[cols];
        }
         Arrays.sort(ret);
        return ret;
     }
     
     
     
     public static int binarySearch(BigDecimal[] arr,BigDecimal key) {
         int low = 0;
         int high = arr.length -1;
         while (low <= high) {
             int mid = (low + high) >>> 1;
             BigDecimal midVal = arr[mid];
             int cmp = midVal.compareTo(key);
             if (cmp < 0)
                 low = mid + 1;
             else if (cmp > 0)
                 high = mid - 1;
             else
                 return mid; // key found
         }
         return -(low + 1);  // key not found
     }
     
     public static int binaryLikeSearch(BigDecimal[] arr,int l ,int r, BigDecimal x) {
        if(r > l) {
            int mid = l + (r - l) / 2;
            if(BigDecimalUtil.lt(arr[mid - 1], x) &&  BigDecimalUtil.le(x, arr[mid])  ) {
                return mid;
            }else if(BigDecimalUtil.gt(arr[mid], x)) {
                return  binaryLikeSearch(arr, l, mid, x);
            }else {
                return binaryLikeSearch(arr, mid, r, x);
            }
        }
        return 1;
     }
     
     
     public static BigDecimal[][]  cos (BigDecimal[][] data) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] = BigDecimalUtil.cos(data[i][j]);
            }
         }
         return data;
      }
     
     public static BigDecimal[][]  div (BigDecimal[][] data,BigDecimal num) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] =BigDecimalUtil.divide(data[i][j],num);
            }
         }
         return data;
      }
     
     public static  double[][]  div (double[][] data,double num) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] = data[i][j] / num;
            }
         }
         return data;
      }
     
     public static BigDecimal[][]  div (BigDecimal[][] d1,BigDecimal[] d2) {
         int m = d1.length,n =d1[0].length ;
         for (int i = 0; i < m; i++) {
             BigDecimal[] sd1 = d1[i] ;
             for (int j = 0; j < n; j++) {
                 d1[i][j] = BigDecimalUtil.divide(sd1[j],d2[j]);
              }
         }
         return d1;
      }
     
      public static BigDecimal[][] pow(BigDecimal[][] data, int pow) {
          int m = data.length, n = data[0].length;
          for (int i = 0; i < m; i++) {
              for (int j = 0; j < n; j++) {
                  data[i][j] = BigDecimalUtil.pow(data[i][j], pow);
              }
          }
          return data;
      }
     
     public static BigDecimal[]  pow (BigDecimal[] data,int pow) {
         int m = data.length;
         for (int i = 0; i < m; i++) {
             data[i] =  BigDecimalUtil.pow(data[i], pow);
         }
         return data;
      } 
     
     public static BigDecimal sum (BigDecimal[][] data) {
         int m = data.length,n = data[0].length;
         BigDecimal sum = BigDecimal.ZERO;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                sum = sum.add(data[i][j]);
            }
         }
         return sum;
      } 
     
     public static BigDecimal sum (BigDecimal[] data) {
         int m = data.length;
         BigDecimal sum =BigDecimal.ZERO;
         for (int i = 0; i < m; i++) {
             sum = sum.add(data[i]);
         }
         return sum;
      } 
     
     public static BigDecimal[]  div (BigDecimal[] data,BigDecimal num) {
         int m = data.length;
         for (int i = 0; i < m; i++) {
             data[i] = BigDecimalUtil.divide(data[i],num) ;
         }
         return data;
      }
     
     public static BigDecimal[][]  mul (BigDecimal[][] data,BigDecimal num) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] = BigDecimalUtil.multiply(data[i][j],num);
            }
         }
         return data;
      }
     
     
     public static BigDecimal[][]  mul (BigDecimal[][] data,double num) {
         return mul(data, BigDecimal.valueOf(num));
      }
     

     public static  double[][]   muld (double[][] data,double num) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] = data[i][j] * num;
            }
         }
         return data;
      }
     public static BigDecimal[][]  mul (BigDecimal[][] d1,BigDecimal[] d2) {
         int m = d1.length,n =d1[0].length ;
         for (int i = 0; i < m; i++) {
             BigDecimal[] sd1 = d1[i] ;
             for (int j = 0; j < n; j++) {
                 d1[i][j] = BigDecimalUtil.multiply(sd1[j], d2[j]);
              }
         }
         return d1;
      }
     
     public static BigDecimal[]  mul (BigDecimal[] data,BigDecimal num) {
         int m = data.length;
         for (int i = 0; i < m; i++) {
             data[i] = BigDecimalUtil.multiply(data[i],num);
         }
         return data;
      }
     
     
     public static double[][]  add (double[][] data,double num) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] = data[i][j] + num;
            }
         }
         return data;
      }
     
     public static BigDecimal[][]  add (BigDecimal[][] data,BigDecimal num) {
         int m = data.length,n = data[0].length;
         for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                data[i][j] = data[i][j].add(num);
            }
         }
         return data;
      }
     
     public static BigDecimal[]  add (BigDecimal[] d1,BigDecimal[] d2) {
         int m = d1.length;
         BigDecimal[] c =  new BigDecimal[m];
         for (int i = 0; i < m; i++) {
             c[i] = d1[i].add(d2[i]);
         }
         return c;
      }
     
     public static double[] transDoubleArrays(BigDecimal[] d1) {
         int m = d1.length;
         double[] c =  new  double[m];
         for (int i = 0; i < m; i++) {
             c[i] = d1[i].doubleValue();
         }
         return c;
     }
     
     public static BigDecimal[][] transBigDecimalArrays(double[][] data) {
         int m = data.length,n = data[0].length;
         BigDecimal[][] c =  new BigDecimal[m][n];
         for (int i = 0; i < m; i++) {
             for (int j = 0; j < n; j++) {
                c[i][j] = BigDecimal.valueOf(data[i][j]);
             }
          }
         return c;
     }
     
     public static double[] transDoubleArrays(int[] d1) {
         int m = d1.length;
         double[] c =  new  double[m];
         for (int i = 0; i < m; i++) {
             c[i] = d1[i];
         }
         return c;
     }
     
     public static double [][] mergeArray(double[][] src,double[][] tar) {
         int srcH = src.length,srcW = src[0].length,
             tarH = tar.length,tarW = tar[0].length;
         double [][] ret =  new double [srcH+tarH][srcW>tarW?srcW:tarW];
         for (int yIndex = 0; yIndex < srcH; yIndex++) {
             for (int xIndex = 0; xIndex < srcW; xIndex++) {
                 ret[yIndex][xIndex] =  src[yIndex][xIndex];
             }
         }
         for (int yIndex = 0; yIndex < tarH; yIndex++) {
             for (int xIndex = 0; xIndex < tarW; xIndex++) {
                 ret[yIndex+srcH][xIndex] =  tar[yIndex][xIndex];
             }
         }
         return ret;
     }
     
     
     public static  double[][] getArrayByCols(double[][] data,int start ,int end) {
         double[][] ret = new double[data.length][end-start];
         int h = data.length;
         int aYi = 0;
         for (int yIndex = 0; yIndex < h; yIndex++) {
             for (int xIndex = start; xIndex < end; xIndex++) {
                 ret[aYi][xIndex-start] =  data[yIndex][xIndex];
             }
             aYi++;
         }
         return ret;
     }
     
     
     public static  double[][] getArrayByRows(double[][] data,int start ,int end) {
         double[][] ret = new double[end-start][data[0].length];
         int w = data[0].length;
         int aYi = 0;
         for (int yIndex = start; yIndex < end; yIndex++) {
             for (int xIndex = 0; xIndex < w; xIndex++) {
                 ret[aYi][xIndex] =  data[yIndex][xIndex];
             }
             aYi++;
         }
         return ret;
     }
     
     
      public static BigDecimal[][] dot(BigDecimal[][] d1, BigDecimal[][] d2) {
          int m = d2.length, n = d2[0].length;
          BigDecimal[][] c = newArray(m, n);
          if (d1.length != d2.length || d1[0].length != d2[0].length) {
              for (int i = 0; i < m; i++) {
                  BigDecimal[] sd2 = d2[i];
                  for (int p = 0; p < d1.length; p++) {
                      BigDecimal[] sd1 = d1[p];
                      BigDecimal sum = BigDecimal.ZERO;
                      for (int j = 0; j < sd1.length; j++) {
                          sum =  sum.add(BigDecimalUtil.multiply(sd1[j], sd2[j])) ;
                      }
                      c[i][p] = sum;
                  }
              }
              return c;
          }
          for (int i = 0; i < m; i++) {
              BigDecimal[] sd1 = d1[i];
              for (int p = 0; p < n; p++) {
                  BigDecimal[] sd2 = coslArr(d2, p);
                  BigDecimal sum = BigDecimal.ZERO;
                  for (int j = 0; j < sd1.length; j++) {
                      sum =  sum.add(BigDecimalUtil.multiply(sd1[j],sd2[j])) ;
                  }
                  c[i][p] = sum;
              }
          }
          return c;
      }
      
      
      public static BigDecimal[][] t(BigDecimal[][] d1) {
          if (d1.length == 0) {
              return null;
          }
          int m = d1.length, n = d1[0].length;
          BigDecimal[][] c = new BigDecimal[n][m];
          for (int i = 0; i < n; i++) {
              BigDecimal[] sd2 = coslArr(d1, i);
              for (int p = 0; p < sd2.length; p++) {
                  c[i][p] = sd2[p];
              }
          }
          return c;
      }


     public static BigDecimal[] coslArr (BigDecimal[][] d1,int cols) {
         int m = d1.length;
         BigDecimal[] c =  new BigDecimal[m];
         for (int i = 0; i < m; i++) {
             c[i] = d1[i][cols];
         }
         return c;
     }
     
     public static BigDecimal[] cross (BigDecimal[] d1,BigDecimal[] d2) {
         if (d1.length != d2.length) {
             return null;
         }
         int m = d1.length,mSize = 0;
         for (int i = 0; i < m; i++) {
             mSize+=i;
         }
         int addIndex = 0;
         BigDecimal[] c =  new BigDecimal[mSize];
         for (int i = 0; i < m; i++) {
             int lastC = m-i-1; 
             if(lastC != -1) {
                 for (int si = 0; si < lastC; si++) {
                     int midC = lastC-si-1;
                     c[addIndex] =   BigDecimalUtil.multiply(d2[lastC],d1[midC]).subtract(
                         BigDecimalUtil.multiply(d2[midC], d1[lastC]));
                     addIndex++;
                 }
             }
         }
         return c;
     }
     
     /**
      * 目前只支持一维数组堆叠
      * @param d
      * @return
      */
     public static BigDecimal[][] stack (BigDecimal[] ... d) {
         int length = d.length,maxW = 0;
         for (int i = 0; i < length; i++) {
             if(d[i].length > maxW) {
                 maxW = d[i].length;
             }
         }
         BigDecimal[][] c =  new BigDecimal[length][maxW];
         for (int i = 0; i < length; i++) {
             int lastC =  d[i].length; 
             for (int si = 0; si < lastC; si++) {
                 c[i][si] = d[i][si];
             }
         }
         return c;
     }
     
     /**
      * 数组拆分，1拆2
      * @param d
      * @param row
      * @param cols
      * @return
      */
     public static BigDecimal[][] reshape (BigDecimal [] d,int cols,int row) {
         BigDecimal [][] d1 = newArray(row, cols);
         int index = 0;
         int m = d1.length;
         for (int i = 0; i < m; i++) {
             for (int i2 = 0; i2 < cols; i2++) {
                 if(index >= d.length) {
                     break;
                 }
                 d1[i][i2] = d[index];
                 index ++;
             }
         }
         return d1;
     }
     
     public static int[][] reshape (int [] d,int cols,int row) {
         int [][] d1 =  new int[row][cols];
         int index = 0;
         int m = d1.length;
         for (int i = 0; i < m; i++) {
             for (int i2 = 0; i2 < cols; i2++) {
                 if(index >= d.length) {
                     break;
                 }
                 d1[i][i2] = d[index];
                 index ++;
             }
         }
         return d1;
     }
     
     
     
     public static BigDecimal[] flatten (BigDecimal [][] d1) {
         int size = 0,iSzie = 0;
         int m = d1.length, n = d1[0].length;
         for (int i = 0; i < m; i++) {
             for (int p = 0; p < n; p++) {
                 size++;
             }
         }
         BigDecimal[] ret =  newArray(size);
         for (int i = 0; i < m; i++) {
             for (int p = 0; p < n; p++) {
                 ret[iSzie] = d1[i][p];
                 iSzie++;
             }
         }
         return ret;
     }
     
     public static void test( int calcBandArray[]) {
         calcBandArray[2] = 1;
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
     
     
     public static double[] histogramCalc(int rows,int cols,double ratio , int[] hist) {
         int min_gray = 0 ,max_gray = 0;
         double[] gray = new double[2];
         int minIndex = (int)(ratio * rows * cols),maxIndex = (int)((1 - ratio) * rows*cols),sum = 0;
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
     
     /**
      * 是用于统计数组中非零元素的个数
      * @param data
      * @return
      */
     
     public static  int countNonzero(double[][] data) {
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
     
     public static void main(String[] args) throws Exception {
         int calcBandArray[] = {1,2,3,4,5,6,7};
         
        System.out.println(JacksonUtil.toJsonString(calcBandArray));
        test(calcBandArray);
        System.out.println(JacksonUtil.toJsonString(calcBandArray));
         
         BigDecimal []  t2= {BigDecimal.valueOf(1), BigDecimal.valueOf(2), BigDecimal.valueOf(2)};
         
         BigDecimal []  t3= {new BigDecimal(1),new BigDecimal(5)};
         
         
         BigDecimal [][] t4= {{BigDecimal.valueOf(1),BigDecimal.valueOf(2)},
             {BigDecimal.valueOf(3),BigDecimal.valueOf(4)}};
         
         System.out.println(JacksonUtil.toJsonString(t3));
         BigDecimal [] t3C = new BigDecimal[2];
         System.arraycopy(t3, 0, t3C, 0, 2);
         System.out.println(JacksonUtil.toJsonString(t3C));
         t3C[1] = BigDecimal.valueOf(8);
         System.out.println(JacksonUtil.toJsonString(t3C));
         System.out.println(JacksonUtil.toJsonString(t3));
         
//         String str = "[[-0.12813824  0.99175452  0.00023109] [-0.99178486 -0.12815217  0.00208524] [ 0.00210034  0.00000808  0.99999781]]";
//         pythonArrayTrans(str);
//         System.out.println(JacksonUtil.toJsonString(ArrayUtils.sub(calcBandArray, 0, 7)));
//         String strs = JacksonUtil.toJsonString(binarySearch(t2, BigDecimal.valueOf(2)));
//         System.out.println(strs);
//         System.out.println(Math.pow(2, 2));
    }

}
