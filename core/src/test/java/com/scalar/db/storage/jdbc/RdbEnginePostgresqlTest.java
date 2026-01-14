package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import org.junit.jupiter.api.Test;

class RdbEnginePostgresqlTest { // PostgreSQL关系数据库引擎测试类，用于验证PostgreSQL特定的数据库行为和SQL生成逻辑

  @Test
  void createTableInternalSqlsAfterCreateTable_GivenSameClusteringOrders_ShouldNotCreateIndex() { // 测试方法：验证当聚类键顺序与表定义顺序一致时，PostgreSQL不需要创建额外的索引
    // Arrange // 准备测试数据和对象
    RdbEngineStrategy rdbEngine = new RdbEnginePostgresql(); // 创建PostgreSQL数据库引擎策略实例
    TableMetadata metadata = // 构建表元数据对象，包含分区键和聚类键定义
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk") // 添加分区键"pk"
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键"ck1"，设置为升序
            .addClusteringKey("ck2", Order.DESC) // 添加聚类键"ck2"，设置为降序
            .addColumn("pk", DataType.INT) // 添加列"pk"，数据类型为INT
            .addColumn("ck1", DataType.INT) // 添加列"ck1"，数据类型为INT
            .addColumn("ck2", DataType.INT) // 添加列"ck2"，数据类型为INT
            .build(); // 构建表元数据对象

    // Act // 执行被测试的操作
    String[] sqls = // 获取创建表后需要执行的SQL语句数组
        rdbEngine.createTableInternalSqlsAfterCreateTable( // 调用PostgreSQL引擎的创建表后处理方法
            false, "myschema", "mytable", metadata, false); // 参数：是否需要额外索引为false，schema为"myschema"，表名为"mytable"，使用构建的元数据，不包含元数据解耦

    // Assert // 验证结果是否符合预期
    assertThat(sqls).hasSize(0); // 断言SQL数组大小为0，表示不需要创建额外的索引
  }

  @Test
  void createTableInternalSqlsAfterCreateTable_GivenDifferentClusteringOrders_ShouldCreateIndex() { // 测试方法：验证当聚类键顺序与表定义顺序不一致时，PostgreSQL需要创建唯一索引来保证排序
    // Arrange // 准备测试数据和对象
    RdbEngineStrategy rdbEngine = new RdbEnginePostgresql(); // 创建PostgreSQL数据库引擎策略实例
    TableMetadata metadata = // 构建表元数据对象，包含分区键和聚类键定义
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk") // 添加分区键"pk"
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键"ck1"，设置为升序
            .addClusteringKey("ck2", Order.DESC) // 添加聚类键"ck2"，设置为降序
            .addColumn("pk", DataType.INT) // 添加列"pk"，数据类型为INT
            .addColumn("ck1", DataType.INT) // 添加列"ck1"，数据类型为INT
            .addColumn("ck2", DataType.INT) // 添加列"ck2"，数据类型为INT
            .build(); // 构建表元数据对象

    // Act // 执行被测试的操作
    String[] sqls = // 获取创建表后需要执行的SQL语句数组
        rdbEngine.createTableInternalSqlsAfterCreateTable( // 调用PostgreSQL引擎的创建表后处理方法
            true, "myschema", "mytable", metadata, false); // 参数：是否需要额外索引为true，schema为"myschema"，表名为"mytable"，使用构建的元数据，不包含元数据解耦

    // Assert // 验证结果是否符合预期
    assertThat(sqls).hasSize(1); // 断言SQL数组大小为1，表示需要创建一个索引
    assertThat(sqls[0]).startsWith("CREATE UNIQUE INDEX "); // 断言第一个SQL语句以"CREATE UNIQUE INDEX "开头，验证创建的是唯一索引
  }
}
