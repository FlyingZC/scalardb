package com.scalar.db.storage.objectstorage; // 对象存储包，包含基于对象存储的ScalarDB实现

import com.google.common.collect.Ordering; // Google Guava库的排序工具类
import com.scalar.db.api.Scan; // ScalarDB的扫描操作API
import com.scalar.db.api.TableMetadata; // 表元数据接口，包含表的结构信息
import com.scalar.db.io.Column; // ScalarDB的列抽象类，表示一个数据列
import com.scalar.db.io.DataType; // 数据类型枚举，定义支持的数据类型
import java.util.Comparator; // Java标准库的比较器接口
import java.util.Map; // Java标准库的Map接口

public class ClusteringKeyComparator implements Comparator<Map<String, Object>> { // 聚簇键比较器类，用于比较两个聚簇键Map，实现Comparator接口以支持排序操作
  private final TableMetadata metadata; // 表元数据引用，用于获取聚簇键名称、排序顺序和数据类型信息，该字段在构造函数初始化后不可变

  public ClusteringKeyComparator(TableMetadata metadata) { // 构造函数，接收表元数据参数用于初始化比较器
    this.metadata = metadata; // 将传入的表元数据赋值给成员变量，用于后续比较操作
  }

  @Override
  public int compare(Map<String, Object> clusteringKey1, Map<String, Object> clusteringKey2) { // 比较方法，接收两个聚簇键Map，返回比较结果（负数表示小于，0表示相等，正数表示大于）
    for (String columnName : metadata.getClusteringKeyNames()) { // 遍历表的所有聚簇键列名，按定义顺序逐个比较
      Scan.Ordering.Order order = metadata.getClusteringOrder(columnName); // 获取当前聚簇键列的排序顺序（升序ASC或降序DESC）

      DataType dataType = metadata.getColumnDataType(columnName); // 获取当前聚簇键列的数据类型
      Column<?> column1 = // 将第一个聚簇键Map中当前列的值转换为Column对象，使用ColumnValueMapper进行类型安全的转换
          ColumnValueMapper.convert(clusteringKey1.get(columnName), columnName, dataType);
      Column<?> column2 = // 将第二个聚簇键Map中当前列的值转换为Column对象，使用ColumnValueMapper进行类型安全的转换
          ColumnValueMapper.convert(clusteringKey2.get(columnName), columnName, dataType);

      int cmp = // 根据排序顺序比较两个Column对象，升序时直接比较，降序时交换比较顺序
          order == Scan.Ordering.Order.ASC
              ? Ordering.natural().compare(column1, column2) // 升序：使用自然顺序比较column1和column2
              : Ordering.natural().compare(column2, column1); // 降序：交换比较顺序，比较column2和column1
      if (cmp != 0) { // 如果当前列的比较结果不为0，说明两个聚簇键在此列上已有差异
        return cmp; // 直接返回比较结果，无需继续比较后续列（遵循字典序比较规则）
      }
    }
    return 0; // 所有聚簇键列都比较完毕且都相等，返回0表示两个聚簇键相等
  }
}
