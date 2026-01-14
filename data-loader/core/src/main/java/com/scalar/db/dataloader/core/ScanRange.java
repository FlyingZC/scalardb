package com.scalar.db.dataloader.core;

import com.scalar.db.io.Key;
import lombok.Value;

/** The scan range which is used in data export scan filtering */ // 用于数据导出时的扫描范围过滤，定义了扫描的起始和结束键值及其包含性
@SuppressWarnings("SameNameButDifferent") // 抑制同名但不同类型的警告
@Value // Lombok注解，自动生成getter、equals、hashCode、toString等方法，使类成为不可变值对象
public class ScanRange { // 扫描范围类，用于在ScalarDB数据导出工具中定义扫描数据的范围边界，支持包含或排除边界值的灵活配置
  /** The key for scan start filter */ // 扫描起始过滤键，定义扫描范围的起始位置
  Key scanStartKey; // 扫描起始键，用于指定数据导出扫描的起始点，必须是ScalarDB的Key对象
  /** The key for scan end filter */ // 扫描结束过滤键，定义扫描范围的结束位置
  Key scanEndKey; // 扫描结束键，用于指定数据导出扫描的结束点，必须是ScalarDB的Key对象
  /** To include the scan start key value in the export data scan */ // 是否在导出数据扫描中包含起始键值
  boolean isStartInclusive; // 起始包含标志，true表示扫描结果包含起始键对应的记录，false表示不包含
  /** To include the scan end key value in the export data scan */ // 是否在导出数据扫描中包含结束键值
  boolean isEndInclusive; // 结束包含标志，true表示扫描结果包含结束键对应的记录，false表示不包含
}
