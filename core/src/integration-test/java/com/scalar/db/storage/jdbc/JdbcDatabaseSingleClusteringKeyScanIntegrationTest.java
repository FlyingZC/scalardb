package com.scalar.db.storage.jdbc; // JDBC存储引擎测试包

import com.google.common.collect.ImmutableList; // 导入Google Guava的不可变列表工具类
import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变映射工具类
import com.scalar.db.api.DistributedStorageSingleClusteringKeyScanIntegrationTestBase; // 导入分布式存储单聚类键扫描集成测试基类
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.io.Column; // 导入数据库列操作类
import com.scalar.db.io.DataType; // 导入数据类型枚举类
import java.util.List; // 导入Java列表接口
import java.util.Properties; // 导入Java属性配置类
import java.util.Random; // 导入Java随机数生成类

public class JdbcDatabaseSingleClusteringKeyScanIntegrationTest // JDBC数据库单聚类键扫描集成测试类，继承自分布式存储单聚类键扫描集成测试基类，用于测试JDBC存储引擎在单聚类键场景下的扫描功能
    extends DistributedStorageSingleClusteringKeyScanIntegrationTestBase { // 继承基类以复用测试逻辑

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于适配不同数据库（Oracle、PostgreSQL、MySQL等）的特性差异

  @Override // 覆盖父类方法
  protected Properties getProperties(String testName) { // 获取测试用的数据库连接属性配置，参数testName为测试名称用于标识测试场景
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv工具类获取基础数据库属性配置，根据测试名称加载对应的配置
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 创建JDBC配置对象，封装数据库连接参数和引擎类型等配置信息
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建对应的关系型数据库引擎策略实例，用于后续数据库特性适配操作
    return properties; // 返回配置好的属性对象供测试使用
  }

  @Override // 覆盖父类方法
  protected Column<?> getColumnWithRandomValue( // 生成指定数据类型的随机值列对象，参数random为随机数生成器，columnName为列名，dataType为数据类型
      Random random, String columnName, DataType dataType) { // 方法参数列表，包含随机生成器、列名和数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库，因为Oracle对DOUBLE类型有特殊处理要求
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // 返回Oracle兼容的随机DOUBLE值，避免精度溢出或格式不兼容问题
      }
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非Oracle数据库或非DOUBLE类型，调用父类方法生成随机值列对象
  }

  @Override // 覆盖父类方法
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取指定数据类型的最小值列对象，参数columnName为列名，dataType为数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getMinOracleDoubleValue(columnName); // 返回Oracle支持的最小DOUBLE值，避免超出Oracle数值范围
      }
    }
    if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为DB2数据库
      if (dataType == DataType.FLOAT) { // 如果数据类型为FLOAT类型
        return JdbcTestUtils.getMinDb2FloatValue(columnName); // 返回DB2支持的最小FLOAT值，适配DB2的浮点数范围限制
      }
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getMinDb2DoubleValue(columnName); // 返回DB2支持的最小DOUBLE值，适配DB2的双精度浮点数范围限制
      }
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于其他数据库引擎，调用父类方法获取最小值列对象
  }

  @Override // 覆盖父类方法
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取指定数据类型的最大值列对象，参数columnName为列名，dataType为数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getMaxOracleDoubleValue(columnName); // 返回Oracle支持的最大DOUBLE值，避免超出Oracle数值范围
      }
    }
    if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为SQL Server数据库
      if (dataType == DataType.TEXT) { // 如果数据类型为TEXT类型
        return JdbcTestUtils.getMaxSqlServerTextValue(columnName); // 返回SQL Server支持的最大TEXT值，适配SQL Server的文本长度限制
      }
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于其他数据库引擎，调用父类方法获取最大值列对象
  }

  @Override // 覆盖父类方法
  protected List<DataType> getClusteringKeyTypes() { // 获取聚类键支持的数据类型列表，用于过滤掉不兼容的数据类型
    // TIMESTAMP WITH TIME ZONE type cannot be used as a primary key in Oracle // 注释说明：Oracle数据库不支持TIMESTAMP WITH TIME ZONE类型作为主键
    // BLOB type cannot be used as a clustering key in Db2 // 注释说明：DB2数据库不支持BLOB类型作为聚类键
    return JdbcTestUtils.filterDataTypes( // 调用JdbcTestUtils工具类过滤不兼容的数据类型
        super.getClusteringKeyTypes(), // 获取父类定义的基础聚类键数据类型列表
        rdbEngine, // 传入当前数据库引擎策略对象
        ImmutableMap.of( // 创建不可变映射，定义各数据库引擎不支持的数据类型列表
            RdbEngineOracle.class, // Oracle数据库引擎类
            ImmutableList.of(DataType.TIMESTAMPTZ, DataType.BLOB), // Oracle不支持TIMESTAMP WITH TIME ZONE和BLOB类型
            RdbEngineDb2.class, // DB2数据库引擎类
            ImmutableList.of(DataType.BLOB))); // DB2不支持BLOB类型
  }
}