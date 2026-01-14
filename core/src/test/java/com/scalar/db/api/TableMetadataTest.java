package com.scalar.db.api; // 包声明，定义该测试类所属的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入，用于断言验证测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入，用于验证异常抛出情况

import com.scalar.db.api.Scan.Ordering.Order; // 导入Scan.Ordering.Order枚举，用于定义聚类键的排序方向
import com.scalar.db.io.DataType; // 导入DataType枚举，定义支持的数据类型
import java.util.Iterator; // 导入Iterator接口，用于遍历集合元素
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class TableMetadataTest { // 测试类，用于测试TableMetadata类的构建器模式和各种操作功能

  private static final String COL_NAME1 = "c1"; // 定义静态常量列名c1，用于测试
  private static final String COL_NAME2 = "c2"; // 定义静态常量列名c2，用于测试
  private static final String COL_NAME3 = "c3"; // 定义静态常量列名c3，用于测试
  private static final String COL_NAME4 = "c4"; // 定义静态常量列名c4，用于测试
  private static final String COL_NAME5 = "c5"; // 定义静态常量列名c5，用于测试
  private static final String COL_NAME6 = "c6"; // 定义静态常量列名c6，用于测试
  private static final String COL_NAME7 = "c7"; // 定义静态常量列名c7，用于测试
  private static final String COL_NAME8 = "c8"; // 定义静态常量列名c8，用于测试
  private static final String COL_NAME9 = "c9"; // 定义静态常量列名c9，用于测试
  private static final String COL_NAME10 = "c10"; // 定义静态常量列名c10，用于测试
  private static final String COL_NAME11 = "c11"; // 定义静态常量列名c11，用于测试

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void builder_ProperParametersGiven_ShouldReturnProperTableMetadata() { // 测试方法：验证当提供正确参数时，构建器能正确创建TableMetadata对象
    // Arrange // 测试准备阶段：准备测试数据和构建器
    TableMetadata.Builder builder = // 创建TableMetadata构建器对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，数据类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，数据类型为TEXT
            .addColumn(COL_NAME3, DataType.TEXT) // 添加列c3，数据类型为TEXT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，数据类型为INT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加列c7，数据类型为BIGINT
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加列c8，数据类型为FLOAT
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加列c9，数据类型为DOUBLE
            .addColumn(COL_NAME10, DataType.BOOLEAN, true) // 添加列c10，数据类型为BOOLEAN，标记为加密列
            .addColumn(COL_NAME11, DataType.BLOB, true) // 添加列c11，数据类型为BLOB，标记为加密列
            .addPartitionKey(COL_NAME2) // 添加分区键c2
            .addPartitionKey(COL_NAME1) // 添加分区键c1，分区键顺序为c2、c1
            .addClusteringKey(COL_NAME4, Order.ASC) // 添加聚类键c4，排序方向为升序
            .addClusteringKey(COL_NAME3, Order.DESC) // 添加聚类键c3，排序方向为降序
            .addSecondaryIndex(COL_NAME5) // 添加二级索引c5
            .addSecondaryIndex(COL_NAME6); // 添加二级索引c6

    // Act // 测试执行阶段：构建TableMetadata对象
    TableMetadata tableMetadata = builder.build(); // 调用build方法创建TableMetadata实例

    // Assert // 测试验证阶段：验证构建结果是否符合预期
    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(11); // 验证列名集合大小为11
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 验证列名包含c1
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 验证列名包含c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 验证列名包含c3
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME4)).isTrue(); // 验证列名包含c4
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME5)).isTrue(); // 验证列名包含c5
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME6)).isTrue(); // 验证列名包含c6
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME7)).isTrue(); // 验证列名包含c7
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME8)).isTrue(); // 验证列名包含c8
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME9)).isTrue(); // 验证列名包含c9
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME10)).isTrue(); // 验证列名包含c10
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME11)).isTrue(); // 验证列名包含c11

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.INT); // 验证c1的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.TEXT); // 验证c2的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.TEXT); // 验证c3的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME4)).isEqualTo(DataType.INT); // 验证c4的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME5)).isEqualTo(DataType.INT); // 验证c5的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME6)).isEqualTo(DataType.TEXT); // 验证c6的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME7)).isEqualTo(DataType.BIGINT); // 验证c7的数据类型为BIGINT
    assertThat(tableMetadata.getColumnDataType(COL_NAME8)).isEqualTo(DataType.FLOAT); // 验证c8的数据类型为FLOAT
    assertThat(tableMetadata.getColumnDataType(COL_NAME9)).isEqualTo(DataType.DOUBLE); // 验证c9的数据类型为DOUBLE
    assertThat(tableMetadata.getColumnDataType(COL_NAME10)).isEqualTo(DataType.BOOLEAN); // 验证c10的数据类型为BOOLEAN
    assertThat(tableMetadata.getColumnDataType(COL_NAME11)).isEqualTo(DataType.BLOB); // 验证c11的数据类型为BLOB

    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(2); // 验证分区键数量为2
    Iterator<String> iterator = tableMetadata.getPartitionKeyNames().iterator(); // 获取分区键迭代器
    assertThat(iterator.next()).isEqualTo(COL_NAME2); // 验证第一个分区键为c2
    assertThat(iterator.next()).isEqualTo(COL_NAME1); // 验证第二个分区键为c1

    assertThat(tableMetadata.getClusteringKeyNames().size()).isEqualTo(2); // 验证聚类键数量为2
    iterator = tableMetadata.getClusteringKeyNames().iterator(); // 获取聚类键迭代器
    assertThat(iterator.next()).isEqualTo(COL_NAME4); // 验证第一个聚类键为c4
    assertThat(iterator.next()).isEqualTo(COL_NAME3); // 验证第二个聚类键为c3

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 验证c1不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 验证c2不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isEqualTo(Scan.Ordering.Order.DESC); // 验证c3的排序为降序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME4)).isEqualTo(Scan.Ordering.Order.ASC); // 验证c4的排序为升序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME5)).isNull(); // 验证c5不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME6)).isNull(); // 验证c6不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME7)).isNull(); // 验证c7不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME8)).isNull(); // 验证c8不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME9)).isNull(); // 验证c9不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME10)).isNull(); // 验证c10不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME11)).isNull(); // 验证c11不是聚类键，排序为null

    assertThat(tableMetadata.getSecondaryIndexNames().size()).isEqualTo(2); // 验证二级索引数量为2
    assertThat(tableMetadata.getSecondaryIndexNames().contains(COL_NAME5)).isTrue(); // 验证二级索引包含c5
    assertThat(tableMetadata.getSecondaryIndexNames().contains(COL_NAME6)).isTrue(); // 验证二级索引包含c6

    assertThat(tableMetadata.getEncryptedColumnNames()).containsOnly(COL_NAME10, COL_NAME11); // 验证加密列只包含c10和c11
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void builder_NoColumnsGiven_ShouldThrowIllegalStateException() { // 测试方法：验证当没有添加任何列时，构建器应抛出IllegalStateException异常
    // Arrange // 测试准备阶段：创建空的构建器
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建空构建器，不添加任何列

    // Act Assert // 测试执行和验证阶段：验证调用build方法抛出IllegalStateException异常
    assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class); // 验证build方法抛出IllegalStateException异常
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void builder_NoPartitionKeysGiven_ShouldThrowIllegalStateException() { // 测试方法：验证当没有添加分区键时，构建器应抛出IllegalStateException异常
    // Arrange // 测试准备阶段：创建构建器并添加列，但不添加分区键
    TableMetadata.Builder builder = // 创建TableMetadata构建器对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，数据类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，数据类型为TEXT
            .addColumn(COL_NAME3, DataType.TEXT) // 添加列c3，数据类型为TEXT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，数据类型为INT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加列c7，数据类型为BIGINT
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加列c8，数据类型为FLOAT
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加列c9，数据类型为DOUBLE
            .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加列c10，数据类型为BOOLEAN
            .addColumn(COL_NAME11, DataType.BLOB); // 添加列c11，数据类型为BLOB

    // Act Assert // 测试执行和验证阶段：验证调用build方法抛出IllegalStateException异常
    assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class); // 验证build方法抛出IllegalStateException异常
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void
      builder_PartitionKeysGivenButNoColumnDefinitionOfThemGiven_ShouldThrowIllegalStateException() { // 测试方法：验证当添加了分区键但没有定义对应列时，构建器应抛出IllegalStateException异常
    // Arrange // 测试准备阶段：创建构建器，添加部分列，但添加了未定义列的分区键
    TableMetadata.Builder builder = // 创建TableMetadata构建器对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME3, DataType.TEXT) // 添加列c3，数据类型为TEXT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，数据类型为INT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加列c7，数据类型为BIGINT
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加列c8，数据类型为FLOAT
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加列c9，数据类型为DOUBLE
            .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加列c10，数据类型为BOOLEAN
            .addColumn(COL_NAME11, DataType.BLOB) // 添加列c11，数据类型为BLOB
            .addPartitionKey(COL_NAME2) // 添加分区键c2，但c2列未定义
            .addPartitionKey(COL_NAME1); // 添加分区键c1，但c1列未定义

    // Act Assert // 测试执行和验证阶段：验证调用build方法抛出IllegalStateException异常
    assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class); // 验证build方法抛出IllegalStateException异常
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void
      builder_ClusteringKeysGivenButNoColumnDefinitionOfThemGiven_ShouldThrowIllegalStateException() { // 测试方法：验证当添加了聚类键但没有定义对应列时，构建器应抛出IllegalStateException异常
    // Arrange // 测试准备阶段：创建构建器，添加部分列和分区键，但添加了未定义列的聚类键
    TableMetadata.Builder builder = // 创建TableMetadata构建器对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，数据类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，数据类型为TEXT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加列c7，数据类型为BIGINT
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加列c8，数据类型为FLOAT
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加列c9，数据类型为DOUBLE
            .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加列c10，数据类型为BOOLEAN
            .addColumn(COL_NAME11, DataType.BLOB) // 添加列c11，数据类型为BLOB
            .addPartitionKey(COL_NAME2) // 添加分区键c2
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .addClusteringKey(COL_NAME4, Order.ASC) // 添加聚类键c4，排序为升序，但c4列未定义
            .addClusteringKey(COL_NAME3, Order.DESC); // 添加聚类键c3，排序为降序，但c3列未定义

    // Act Assert // 测试执行和验证阶段：验证调用build方法抛出IllegalStateException异常
    assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class); // 验证build方法抛出IllegalStateException异常
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void builder_basedOnAnotherTableMetadata_ShouldReturnProperTableMetadata() { // 测试方法：验证基于现有TableMetadata创建新构建器，并修改后的结果正确
    // Arrange // 测试准备阶段：创建基础TableMetadata对象
    TableMetadata base = // 创建基础TableMetadata对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，数据类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，数据类型为TEXT
            .addColumn(COL_NAME3, DataType.TEXT) // 添加列c3，数据类型为TEXT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，数据类型为INT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加列c7，数据类型为BIGINT
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加列c8，数据类型为FLOAT
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加列c9，数据类型为DOUBLE
            .addColumn(COL_NAME10, DataType.BOOLEAN, true) // 添加列c10，数据类型为BOOLEAN，标记为加密列
            .addColumn(COL_NAME11, DataType.BLOB, true) // 添加列c11，数据类型为BLOB，标记为加密列
            .addPartitionKey(COL_NAME2) // 添加分区键c2
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .addClusteringKey(COL_NAME4, Order.ASC) // 添加聚类键c4，排序为升序
            .addClusteringKey(COL_NAME3, Order.DESC) // 添加聚类键c3，排序为降序
            .addSecondaryIndex(COL_NAME5) // 添加二级索引c5
            .addSecondaryIndex(COL_NAME6) // 添加二级索引c6
            .build(); // 构建基础TableMetadata对象

    TableMetadata.Builder builder = TableMetadata.newBuilder(base); // 基于base对象创建新的构建器

    // Act // 测试执行阶段：修改构建器并构建新的TableMetadata对象
    TableMetadata tableMetadata = // 创建新的TableMetadata对象
        builder
            .removeColumn(COL_NAME11) // 移除列c11
            .removePartitionKey(COL_NAME1) // 移除分区键c1
            .removeClusteringKey(COL_NAME3) // 移除聚类键c3
            .removeSecondaryIndex(COL_NAME6) // 移除二级索引c6
            .build(); // 构建新的TableMetadata对象

    // Assert // 测试验证阶段：验证修改后的结果正确
    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(10); // 验证列名集合大小为10（移除了c11）
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 验证列名包含c1
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 验证列名包含c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 验证列名包含c3
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME4)).isTrue(); // 验证列名包含c4
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME5)).isTrue(); // 验证列名包含c5
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME6)).isTrue(); // 验证列名包含c6
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME7)).isTrue(); // 验证列名包含c7
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME8)).isTrue(); // 验证列名包含c8
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME9)).isTrue(); // 验证列名包含c9
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME10)).isTrue(); // 验证列名包含c10

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.INT); // 验证c1的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.TEXT); // 验证c2的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.TEXT); // 验证c3的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME4)).isEqualTo(DataType.INT); // 验证c4的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME5)).isEqualTo(DataType.INT); // 验证c5的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME6)).isEqualTo(DataType.TEXT); // 验证c6的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME7)).isEqualTo(DataType.BIGINT); // 验证c7的数据类型为BIGINT
    assertThat(tableMetadata.getColumnDataType(COL_NAME8)).isEqualTo(DataType.FLOAT); // 验证c8的数据类型为FLOAT
    assertThat(tableMetadata.getColumnDataType(COL_NAME9)).isEqualTo(DataType.DOUBLE); // 验证c9的数据类型为DOUBLE
    assertThat(tableMetadata.getColumnDataType(COL_NAME10)).isEqualTo(DataType.BOOLEAN); // 验证c10的数据类型为BOOLEAN

    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(1); // 验证分区键数量为1（移除了c1）
    Iterator<String> iterator = tableMetadata.getPartitionKeyNames().iterator(); // 获取分区键迭代器
    assertThat(iterator.next()).isEqualTo(COL_NAME2); // 验证分区键为c2

    assertThat(tableMetadata.getClusteringKeyNames().size()).isEqualTo(1); // 验证聚类键数量为1（移除了c3）
    iterator = tableMetadata.getClusteringKeyNames().iterator(); // 获取聚类键迭代器
    assertThat(iterator.next()).isEqualTo(COL_NAME4); // 验证聚类键为c4

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 验证c1不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 验证c2不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isNull(); // 验证c3已移除，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME4)).isEqualTo(Scan.Ordering.Order.ASC); // 验证c4的排序为升序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME5)).isNull(); // 验证c5不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME6)).isNull(); // 验证c6不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME7)).isNull(); // 验证c7不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME8)).isNull(); // 验证c8不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME9)).isNull(); // 验证c9不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME10)).isNull(); // 验证c10不是聚类键，排序为null
    assertThat(tableMetadata.getClusteringOrder(COL_NAME11)).isNull(); // 验证c11已移除，排序为null

    assertThat(tableMetadata.getSecondaryIndexNames().size()).isEqualTo(1); // 验证二级索引数量为1（移除了c6）
    assertThat(tableMetadata.getSecondaryIndexNames().contains(COL_NAME5)).isTrue(); // 验证二级索引包含c5

    assertThat(tableMetadata.getEncryptedColumnNames()).containsOnly(COL_NAME10); // 验证加密列只包含c10（c11已移除）
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void builder_RenameColumns_ShouldRenameColumnsInTableMetadataCorrectly() { // 测试方法：验证重命名列功能在TableMetadata中正确工作
    // Arrange // 测试准备阶段：创建构建器并添加列、分区键、聚类键
    TableMetadata.Builder builder = // 创建TableMetadata构建器对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，数据类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，数据类型为TEXT
            .addColumn(COL_NAME3, DataType.TEXT) // 添加列c3，数据类型为TEXT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，数据类型为INT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加列c7，数据类型为BIGINT
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加列c8，数据类型为FLOAT
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加列c9，数据类型为DOUBLE
            .addColumn(COL_NAME10, DataType.BOOLEAN, true) // 添加列c10，数据类型为BOOLEAN，标记为加密列
            .addColumn(COL_NAME11, DataType.BLOB, true) // 添加列c11，数据类型为BLOB，标记为加密列
            .addPartitionKey(COL_NAME2) // 添加分区键c2
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .addClusteringKey(COL_NAME4, Order.ASC) // 添加聚类键c4，排序为升序
            .addClusteringKey(COL_NAME3, Order.DESC); // 添加聚类键c3，排序为降序

    // Act // 测试执行阶段：重命名列、分区键、聚类键并构建TableMetadata对象
    TableMetadata tableMetadata = // 创建TableMetadata对象
        builder
            .renameColumn(COL_NAME2, "new_" + COL_NAME2) // 重命名列c2为new_c2
            .renameColumn(COL_NAME4, "new_" + COL_NAME4) // 重命名列c4为new_c4
            .renameColumn(COL_NAME10, "new_" + COL_NAME10) // 重命名列c10为new_c10
            .renamePartitionKey(COL_NAME2, "new_" + COL_NAME2) // 重命名分区键c2为new_c2
            .renameClusteringKey(COL_NAME4, "new_" + COL_NAME4) // 重命名聚类键c4为new_c4
            .build(); // 构建TableMetadata对象

    // Assert // 测试验证阶段：验证重命名操作正确生效
    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(11); // 验证列名集合大小仍为11
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isFalse(); // 验证列名不再包含c2
    assertThat(tableMetadata.getColumnNames().contains("new_" + COL_NAME2)).isTrue(); // 验证列名包含new_c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME4)).isFalse(); // 验证列名不再包含c4
    assertThat(tableMetadata.getColumnNames().contains("new_" + COL_NAME4)).isTrue(); // 验证列名包含new_c4
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME10)).isFalse(); // 验证列名不再包含c10
    assertThat(tableMetadata.getColumnNames().contains("new_" + COL_NAME10)).isTrue(); // 验证列名包含new_c10
    assertThat(tableMetadata.getPartitionKeyNames().contains(COL_NAME2)).isFalse(); // 验证分区键不再包含c2
    assertThat(tableMetadata.getPartitionKeyNames().contains("new_" + COL_NAME2)).isTrue(); // 验证分区键包含new_c2
    assertThat(tableMetadata.getClusteringKeyNames().contains(COL_NAME4)).isFalse(); // 验证聚类键不再包含c4
    assertThat(tableMetadata.getClusteringKeyNames().contains("new_" + COL_NAME4)).isTrue(); // 验证聚类键包含new_c4
    assertThat(tableMetadata.getEncryptedColumnNames().contains(COL_NAME10)).isFalse(); // 验证加密列不再包含c10
    assertThat(tableMetadata.getEncryptedColumnNames().contains("new_" + COL_NAME10)).isTrue(); // 验证加密列包含new_c10
  }

  @Test // JUnit5测试注解，标记此方法为测试方法
  public void builder_RenameSecondaryIndex_ShouldRenameSecondaryIndexInTableMetadataCorrectly() { // 测试方法：验证重命名二级索引功能在TableMetadata中正确工作
    // Arrange // 测试准备阶段：创建构建器并添加列、分区键、聚类键、二级索引
    TableMetadata.Builder builder = // 创建TableMetadata构建器对象
        TableMetadata.newBuilder() // 获取TableMetadata的构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，数据类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，数据类型为TEXT
            .addColumn(COL_NAME3, DataType.TEXT) // 添加列c3，数据类型为TEXT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，数据类型为INT
            .addColumn(COL_NAME5, DataType.INT) // 添加列c5，数据类型为INT
            .addColumn(COL_NAME6, DataType.TEXT) // 添加列c6，数据类型为TEXT
            .addPartitionKey(COL_NAME2) // 添加分区键c2
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .addClusteringKey(COL_NAME4, Order.ASC) // 添加聚类键c4，排序为升序
            .addClusteringKey(COL_NAME3, Order.DESC) // 添加聚类键c3，排序为降序
            .addSecondaryIndex(COL_NAME5) // 添加二级索引c5
            .addSecondaryIndex(COL_NAME6); // 添加二级索引c6

    // Act // 测试执行阶段：重命名二级索引并构建TableMetadata对象
    TableMetadata tableMetadata = // 创建TableMetadata对象
        builder.renameSecondaryIndex(COL_NAME5, "new_" + COL_NAME5).build(); // 重命名二级索引c5为new_c5并构建对象

    // Assert // 测试验证阶段：验证重命名二级索引操作正确生效
    assertThat(tableMetadata.getSecondaryIndexNames().size()).isEqualTo(2); // 验证二级索引数量仍为2
    assertThat(tableMetadata.getSecondaryIndexNames().contains(COL_NAME5)).isFalse(); // 验证二级索引不再包含c5
    assertThat(tableMetadata.getSecondaryIndexNames().contains("new_" + COL_NAME5)).isTrue(); // 验证二级索引包含new_c5
    assertThat(tableMetadata.getSecondaryIndexNames().contains(COL_NAME6)).isTrue(); // 验证二级索引包含c6（未修改）
  }
}