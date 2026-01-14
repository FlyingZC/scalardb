package com.scalar.db.storage.jdbc;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Sets;
import com.scalar.db.api.DistributedStorageSecondaryIndexIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.util.TestUtils;
import java.util.Arrays;
import java.util.Properties;
import java.util.Random;
import java.util.Set;

public class JdbcDatabaseSecondaryIndexIntegrationTest // JDBC数据库二级索引集成测试类，继承自分布式存储二级索引集成测试基类，用于测试JDBC存储实现的二级索引功能
    extends DistributedStorageSecondaryIndexIntegrationTestBase {

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于适配不同数据库（如Oracle、DB2、SQL Server等）的特性差异

  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性，根据测试名称加载JDBC环境配置并初始化数据库引擎策略
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取测试名称对应的配置属性
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JdbcConfig对象
    rdbEngine = RdbEngineFactory.create(config); // 根据JdbcConfig创建对应的数据库引擎策略实例
    return properties; // 返回配置属性对象
  }

  @Override
  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列对象，针对不同数据库引擎返回符合其特性的随机值
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle
      if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // 返回Oracle兼容的随机DOUBLE值
      }
      // don't allow empty value since Oracle treats empty value as NULL
      return TestUtils.getColumnWithRandomValue(random, columnName, dataType, false); // 返回不允许空字符串的随机列值（Oracle将空字符串视为NULL）
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 调用父类方法获取默认的随机列值
  }

  @Override
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列对象，针对不同数据库引擎返回符合其类型范围的最小值
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle
      if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE
        return JdbcTestUtils.getMinOracleDoubleValue(columnName); // 返回Oracle兼容的DOUBLE类型最小值
      }
      // don't allow empty value since Oracle treats empty value as NULL
      return TestUtils.getColumnWithMinValue(columnName, dataType, false); // 返回不允许空字符串的最小列值（Oracle将空字符串视为NULL）
    }
    if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果当前数据库引擎是DB2
      if (dataType == DataType.FLOAT) { // 如果数据类型是FLOAT
        return JdbcTestUtils.getMinDb2FloatValue(columnName); // 返回DB2兼容的FLOAT类型最小值
      }
      if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE
        return JdbcTestUtils.getMinDb2DoubleValue(columnName); // 返回DB2兼容的DOUBLE类型最小值
      }
    }
    return super.getColumnWithMinValue(columnName, dataType); // 调用父类方法获取默认的最小列值
  }

  @Override
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列对象，针对不同数据库引擎返回符合其类型范围的最大值
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle
      if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE
        return JdbcTestUtils.getMaxOracleDoubleValue(columnName); // 返回Oracle兼容的DOUBLE类型最大值
      }
    }
    if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果当前数据库引擎是SQL Server
      if (dataType == DataType.TEXT) { // 如果数据类型是TEXT
        return JdbcTestUtils.getMaxSqlServerTextValue(columnName); // 返回SQL Server兼容的TEXT类型最大值
      }
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 调用父类方法获取默认的最大列值
  }

  @Override
  protected Set<DataType> getSecondaryIndexTypes() { // 获取可用于创建二级索引的数据类型集合，根据不同数据库引擎过滤掉不支持的数据类型
    // BLOB type cannot be used as a secondary index in Db2
    return Sets.newHashSet( // 创建并返回一个包含支持二级索引的数据类型的集合
        JdbcTestUtils.filterDataTypes( // 调用工具方法过滤数据类型
            Arrays.asList(DataType.values()), // 获取所有数据类型
            rdbEngine, // 传入当前数据库引擎策略
            ImmutableMap.of( // 创建不可变映射，定义各数据库引擎不支持的数据类型
                RdbEngineDb2.class, // DB2数据库引擎
                ImmutableList.of(DataType.BLOB), // DB2不支持BLOB类型作为二级索引
                RdbEngineOracle.class, // Oracle数据库引擎
                ImmutableList.of(DataType.BLOB)))); // Oracle不支持BLOB类型作为二级索引
  }
}
