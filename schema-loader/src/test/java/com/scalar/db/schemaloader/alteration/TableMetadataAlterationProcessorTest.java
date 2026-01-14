package com.scalar.db.schemaloader.alteration; // 表元数据变更处理的测试类包声明

import static org.assertj.core.api.Assertions.entry; // 导入AssertJ的entry断言工具方法，用于验证Map中的键值对
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy; // 导入AssertJ的异常断言工具方法，用于验证是否抛出预期异常
import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat; // 导入AssertJ的通用断言工具方法，用于验证各种条件

import com.scalar.db.api.Scan.Ordering.Order; // 导入Scan排序顺序枚举类型，用于定义聚类键的排序方向
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，用于定义表的结构信息
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的各种数据类型
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前运行初始化代码
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

public class TableMetadataAlterationProcessorTest { // 表元数据变更处理器的单元测试类，用于验证computeAlteration方法在各种场景下的正确性和异常处理

  private static final String NAMESPACE = "ns"; // 静态常量，定义测试用的命名空间名称
  private static final String TABLE = "tbl"; // 静态常量，定义测试用的表名称
  private TableMetadataAlterationProcessor processor; // 表元数据变更处理器实例，作为被测试的主要对象

  @BeforeEach // JUnit5注解，标记初始化方法，在每个测试方法执行前调用
  public void setUp() { // 测试初始化方法，用于在每个测试执行前创建新的处理器实例，确保测试之间的隔离性
    processor = new TableMetadataAlterationProcessor(); // 创建新的表元数据变更处理器实例
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithAddedPartitionKey_ShouldThrowIllegalArgumentException() { // 测试方法：验证当新元数据中添加了分区键时，computeAlteration方法应抛出UnsupportedOperationException异常
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键pk1
        TableMetadata.newBuilder().addPartitionKey("pk1").addColumn("pk1", DataType.TEXT).build(); // 使用构建器模式创建旧元数据，定义分区键pk1及其TEXT类型
    TableMetadata newMetadata = // 声明新的表元数据对象，包含两个分区键pk1和pk2
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加第一个分区键pk1，保持与旧元数据一致
            .addPartitionKey("pk2") // 添加第二个分区键pk2，这是新增的分区键
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("pk2", DataType.TEXT) // 添加pk2列，类型为TEXT
            .build(); // 完成新元数据的构建

    // Act Assert // 测试阶段：执行被测试方法并验证结果
    assertThatThrownBy( // 使用AssertJ的异常断言方法，验证lambda表达式中的代码是否抛出异常
            () -> processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata)) // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，预期会抛出异常
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException，表示不支持的操作
        .hasMessageContaining("partition keys"); // 验证异常消息中包含"partition keys"字符串，确认异常原因与分区键相关
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithAddedClusteringKey_ShouldThrowIllegalArgumentException() { // 测试方法：验证当新元数据中添加了聚类键时，computeAlteration方法应抛出UnsupportedOperationException异常
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键和一个聚类键
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addClusteringKey("ck1") // 添加聚类键ck1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，包含一个分区键和两个聚类键
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addClusteringKey("ck1") // 添加第一个聚类键ck1，保持与旧元数据一致
            .addClusteringKey("ck2") // 添加第二个聚类键ck2，这是新增的聚类键
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .addColumn("ck2", DataType.TEXT) // 添加ck2列，类型为TEXT
            .build(); // 完成新元数据的构建

    // Act Assert // 测试阶段：执行被测试方法并验证结果
    assertThatThrownBy( // 使用AssertJ的异常断言方法，验证lambda表达式中的代码是否抛出异常
            () -> processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata)) // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，预期会抛出异常
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException，表示不支持的操作
        .hasMessageContaining("clustering keys"); // 验证异常消息中包含"clustering keys"字符串，确认异常原因与聚类键相关
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithModifiedClusteringOrder_ShouldThrowIllegalArgumentException() { // 测试方法：验证当新元数据中修改了聚类键的排序顺序时，computeAlteration方法应抛出UnsupportedOperationException异常
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，聚类键ck1的排序顺序为升序ASC
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键ck1，排序顺序为升序ASC
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，聚类键ck1的排序顺序修改为降序DESC
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addClusteringKey("ck1", Order.DESC) // 添加聚类键ck1，排序顺序修改为降序DESC
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .build(); // 完成新元数据的构建

    // Act Assert // 测试阶段：执行被测试方法并验证结果
    assertThatThrownBy( // 使用AssertJ的异常断言方法，验证lambda表达式中的代码是否抛出异常
            () -> processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata)) // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，预期会抛出异常
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException，表示不支持的操作
        .hasMessageContaining("clustering order"); // 验证异常消息中包含"clustering order"字符串，确认异常原因与聚类键排序相关
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithDeletedColumns_ShouldThrowIllegalArgumentException() { // 测试方法：验证当新元数据中删除了列时，computeAlteration方法应抛出UnsupportedOperationException异常
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键、一个聚类键和两个普通列c1
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addClusteringKey("ck1") // 添加聚类键ck1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，删除了c1列，添加了c2列
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addClusteringKey("ck1") // 添加聚类键ck1，保持与旧元数据一致
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .addColumn("c2", DataType.TEXT) // 添加普通列c2，类型为TEXT，c1列被删除了
            .build(); // 完成新元数据的构建

    // Act Assert // 测试阶段：执行被测试方法并验证结果
    assertThatThrownBy( // 使用AssertJ的异常断言方法，验证lambda表达式中的代码是否抛出异常
            () -> processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata)) // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，预期会抛出异常
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException，表示不支持的操作
        .hasMessageContaining("deleted"); // 验证异常消息中包含"deleted"字符串，确认异常原因与删除列相关
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithModifiedDataType_ShouldThrowIllegalArgumentException() { // 测试方法：验证当新元数据中修改了列的数据类型时，computeAlteration方法应抛出UnsupportedOperationException异常
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，c1列的数据类型为TEXT
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addClusteringKey("ck1") // 添加聚类键ck1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，c1列的数据类型修改为BOOLEAN
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addClusteringKey("ck1") // 添加聚类键ck1，保持与旧元数据一致
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，类型为TEXT
            .addColumn("c1", DataType.BOOLEAN) // 添加普通列c1，类型修改为BOOLEAN
            .build(); // 完成新元数据的构建

    // Act Assert // 测试阶段：执行被测试方法并验证结果
    assertThatThrownBy( // 使用AssertJ的异常断言方法，验证lambda表达式中的代码是否抛出异常
            () -> processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata)) // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，预期会抛出异常
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException，表示不支持的操作
        .hasMessageContaining("data type"); // 验证异常消息中包含"data type"字符串，确认异常原因与数据类型修改相关
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithoutChanges_ShouldComputeCorrectAlteration() { // 测试方法：验证当新旧元数据完全相同时，computeAlteration方法应返回空的变更对象
    // Arrange // 测试阶段：准备测试数据，构建相同的旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，与旧元数据完全相同
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，与旧元数据相同
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT，与旧元数据相同
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT，与旧元数据相同
            .build(); // 完成新元数据的构建

    // Act // 测试阶段：执行被测试方法
    TableMetadataAlteration alteration = // 声明表元数据变更对象，用于接收computeAlteration方法的返回值
        processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata); // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，获取变更对象

    // Assert // 测试阶段：验证结果
    assertThat(alteration.getAddedColumnNames()).isEmpty(); // 验证变更对象中新增的列名集合为空，表示没有新增列
    assertThat(alteration.getAddedColumnDataTypes()).isEmpty(); // 验证变更对象中新增的列数据类型映射为空，表示没有新增列
    assertThat(alteration.getAddedSecondaryIndexNames()).isEmpty(); // 验证变更对象中新增的二级索引名称集合为空，表示没有新增二级索引
    assertThat(alteration.getDeletedSecondaryIndexNames()).isEmpty(); // 验证变更对象中删除的二级索引名称集合为空，表示没有删除二级索引
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithAddedColumn_ShouldComputeCorrectAlteration() { // 测试方法：验证当新元数据中新增了列时，computeAlteration方法应正确识别新增的列及其数据类型
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键和一个普通列
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，新增了两个普通列c2和c3
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT，保持与旧元数据一致
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT，保持与旧元数据一致
            .addColumn("c2", DataType.BOOLEAN) // 新增普通列c2，类型为BOOLEAN
            .addColumn("c3", DataType.FLOAT) // 新增普通列c3，类型为FLOAT
            .build(); // 完成新元数据的构建

    // Act // 测试阶段：执行被测试方法
    TableMetadataAlteration alteration = // 声明表元数据变更对象，用于接收computeAlteration方法的返回值
        processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata); // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，获取变更对象

    // Assert // 测试阶段：验证结果
    assertThat(alteration.getAddedColumnNames()).containsExactly("c2", "c3"); // 验证变更对象中新增的列名集合包含c2和c3，且顺序正确
    assertThat(alteration.getAddedColumnDataTypes()) // 验证变更对象中新增的列数据类型映射
        .containsOnly(entry("c2", DataType.BOOLEAN), entry("c3", DataType.FLOAT)); // 验证映射中包含c2->BOOLEAN和c3->FLOAT两个键值对
    assertThat(alteration.getAddedSecondaryIndexNames()).isEmpty(); // 验证变更对象中新增的二级索引名称集合为空，表示没有新增二级索引
    assertThat(alteration.getDeletedSecondaryIndexNames()).isEmpty(); // 验证变更对象中删除的二级索引名称集合为空，表示没有删除二级索引
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithAddedSecondaryIndexes_ShouldComputeCorrectAlteration() { // 测试方法：验证当新元数据中新增了二级索引时，computeAlteration方法应正确识别新增的二级索引
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键和三个普通列，没有二级索引
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .addColumn("c2", DataType.FLOAT) // 添加普通列c2，类型为FLOAT
            .addColumn("c3", DataType.BIGINT) // 添加普通列c3，类型为BIGINT
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，新增了两个二级索引
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT，保持与旧元数据一致
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT，保持与旧元数据一致
            .addColumn("c2", DataType.FLOAT) // 添加普通列c2，类型为FLOAT，保持与旧元数据一致
            .addColumn("c3", DataType.BIGINT) // 添加普通列c3，类型为BIGINT，保持与旧元数据一致
            .addSecondaryIndex("c3") // 新增c3列的二级索引
            .addSecondaryIndex("c1") // 新增c1列的二级索引
            .build(); // 完成新元数据的构建

    // Act // 测试阶段：执行被测试方法
    TableMetadataAlteration alteration = // 声明表元数据变更对象，用于接收computeAlteration方法的返回值
        processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata); // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，获取变更对象

    // Assert // 测试阶段：验证结果
    assertThat(alteration.getAddedColumnNames()).isEmpty(); // 验证变更对象中新增的列名集合为空，表示没有新增列
    assertThat(alteration.getAddedColumnDataTypes()).isEmpty(); // 验证变更对象中新增的列数据类型映射为空，表示没有新增列
    assertThat(alteration.getAddedSecondaryIndexNames()).containsOnly("c1", "c3"); // 验证变更对象中新增的二级索引名称集合包含c1和c3
    assertThat(alteration.getDeletedSecondaryIndexNames()).isEmpty(); // 验证变更对象中删除的二级索引名称集合为空，表示没有删除二级索引
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithDeletedSecondaryIndexes_ShouldComputeCorrectAlteration() { // 测试方法：验证当新元数据中删除了二级索引时，computeAlteration方法应正确识别删除的二级索引
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键、三个普通列和两个二级索引
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .addColumn("c2", DataType.FLOAT) // 添加普通列c2，类型为FLOAT
            .addColumn("c3", DataType.BIGINT) // 添加普通列c3，类型为BIGINT
            .addSecondaryIndex("c3") // 添加c3列的二级索引
            .addSecondaryIndex("c1") // 添加c1列的二级索引
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，删除了一个二级索引c3
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT，保持与旧元数据一致
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT，保持与旧元数据一致
            .addColumn("c2", DataType.FLOAT) // 添加普通列c2，类型为FLOAT，保持与旧元数据一致
            .addColumn("c3", DataType.BIGINT) // 添加普通列c3，类型为BIGINT，保持与旧元数据一致
            .addSecondaryIndex("c1") // 保留c1列的二级索引
            .build(); // 完成新元数据的构建，c3列的二级索引被删除了

    // Act // 测试阶段：执行被测试方法
    TableMetadataAlteration alteration = // 声明表元数据变更对象，用于接收computeAlteration方法的返回值
        processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata); // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，获取变更对象

    // Assert // 测试阶段：验证结果
    assertThat(alteration.getAddedColumnNames()).isEmpty(); // 验证变更对象中新增的列名集合为空，表示没有新增列
    assertThat(alteration.getAddedColumnDataTypes()).isEmpty(); // 验证变更对象中新增的列数据类型映射为空，表示没有新增列
    assertThat(alteration.getAddedSecondaryIndexNames()).isEmpty(); // 验证变更对象中新增的二级索引名称集合为空，表示没有新增二级索引
    assertThat(alteration.getDeletedSecondaryIndexNames()).containsOnly("c3"); // 验证变更对象中删除的二级索引名称集合包含c3
  }

  @Test // JUnit5注解，标记测试方法
  public void computeAlteration_WithAllPossibleAlterations_ShouldComputeCorrectAlteration() { // 测试方法：验证当新元数据中同时包含新增列、新增二级索引和删除二级索引时，computeAlteration方法应正确识别所有变更
    // Arrange // 测试阶段：准备测试数据，构建旧的和新的表元数据对象
    TableMetadata oldMetadata = // 声明旧的表元数据对象，包含一个分区键、三个普通列和两个二级索引
        TableMetadata.newBuilder() // 使用构建器模式开始构建旧元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT
            .addColumn("c2", DataType.FLOAT) // 添加普通列c2，类型为FLOAT
            .addSecondaryIndex("c1") // 添加c1列的二级索引
            .addSecondaryIndex("c2") // 添加c2列的二级索引
            .build(); // 完成旧元数据的构建
    TableMetadata newMetadata = // 声明新的表元数据对象，新增了两个列，新增了两个二级索引，删除了一个二级索引
        TableMetadata.newBuilder() // 使用构建器模式开始构建新元数据
            .addPartitionKey("pk1") // 添加分区键pk1，保持与旧元数据一致
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，类型为TEXT，保持与旧元数据一致
            .addColumn("c1", DataType.TEXT) // 添加普通列c1，类型为TEXT，保持与旧元数据一致
            .addColumn("c2", DataType.FLOAT) // 添加普通列c2，类型为FLOAT，保持与旧元数据一致
            .addColumn("c3", DataType.BIGINT) // 新增普通列c3，类型为BIGINT
            .addColumn("c4", DataType.BLOB) // 新增普通列c4，类型为BLOB
            .addSecondaryIndex("c1") // 保留c1列的二级索引
            .addSecondaryIndex("c3") // 新增c3列的二级索引
            .addSecondaryIndex("c4") // 新增c4列的二级索引
            .build(); // 完成新元数据的构建，c2列的二级索引被删除了

    // Act // 测试阶段：执行被测试方法
    TableMetadataAlteration alteration = // 声明表元数据变更对象，用于接收computeAlteration方法的返回值
        processor.computeAlteration(NAMESPACE, TABLE, oldMetadata, newMetadata); // 调用computeAlteration方法，传入命名空间、表名、旧元数据和新元数据，获取变更对象

    // Assert // 测试阶段：验证结果
    assertThat(alteration.getAddedColumnNames()).containsExactly("c3", "c4"); // 验证变更对象中新增的列名集合包含c3和c4，且顺序正确
    assertThat(alteration.getAddedColumnDataTypes()) // 验证变更对象中新增的列数据类型映射
        .containsOnly(entry("c3", DataType.BIGINT), entry("c4", DataType.BLOB)); // 验证映射中包含c3->BIGINT和c4->BLOB两个键值对
    assertThat(alteration.getAddedSecondaryIndexNames()).containsOnly("c3", "c4"); // 验证变更对象中新增的二级索引名称集合包含c3和c4
    assertThat(alteration.getDeletedSecondaryIndexNames()).containsOnly("c2"); // 验证变更对象中删除的二级索引名称集合包含c2
  }
} // 类结束大括号，标记TableMetadataAlterationProcessorTest类定义的结束
