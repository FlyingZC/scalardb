package com.scalar.db.storage.jdbc; // JDBC存储包，包含JDBC数据库相关的集成测试实现

import com.google.common.collect.ImmutableList; // 导入Google Guava的不可变列表工具类
import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变映射工具类
import com.google.errorprone.annotations.concurrent.LazyInit; // 导入Google Error Prone的延迟初始化注解，用于线程安全的懒加载
import com.scalar.db.api.DistributedStorageMultipleClusteringKeyScanIntegrationTestBase; // 导入分布式存储多聚簇键扫描集成测试基类，定义了测试框架和通用测试方法
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于解析和管理数据库连接配置
import com.scalar.db.io.Column; // 导入列类，表示数据库表中的列及其值
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义了ScalarDB支持的各种数据类型
import java.util.List; // 导入Java标准列表接口
import java.util.Properties; // 导入Java标准属性类，用于存储键值对形式的配置信息
import java.util.Random; // 导入Java随机数生成器类，用于生成测试数据

public class JdbcDatabaseMultipleClusteringKeyScanIntegrationTest // JDBC数据库多聚簇键扫描集成测试类，继承自基类，专门用于测试JDBC存储实现的多聚簇键扫描功能，处理不同关系型数据库引擎的兼容性问题
    extends DistributedStorageMultipleClusteringKeyScanIntegrationTestBase { // 继承多聚簇键扫描集成测试基类，复用测试框架和通用测试逻辑

  @LazyInit private RdbEngineStrategy rdbEngine; // 延迟初始化的关系型数据库引擎策略对象，用于根据不同的数据库类型（如Oracle、MySQL、PostgreSQL等）执行特定的数据库操作和兼容性处理，使用@LazyInit注解确保线程安全的懒加载

  @Override // 重写父类方法，提供JDBC环境的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回对应的数据库连接属性，并初始化数据库引擎策略
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv环境工具类获取指定测试名称的数据库属性配置，包含连接URL、用户名、密码等信息
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用属性配置创建JdbcConfig对象，封装JDBC相关的配置信息，便于后续创建数据库引擎策略
    rdbEngine = RdbEngineFactory.create(config); // 根据JDBC配置创建具体的关系型数据库引擎策略对象，该对象将根据数据库类型提供特定的操作方法（如Oracle、MySQL、PostgreSQL等）
    return properties; // 返回获取到的数据库属性配置，供测试框架使用
  } // 方法结束

  @Override // 重写父类方法，根据数据库引擎类型返回支持的线程数
  protected int getThreadNum() { // 获取并发测试线程数方法，针对不支持并发的数据库引擎返回1，否则返回父类默认值
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 检查当前数据库引擎是否为Oracle，Oracle在某些操作上存在并发限制
      return 1; // 如果是Oracle数据库，返回1表示使用单线程执行测试，避免并发问题
    } // 条件判断结束
    return super.getThreadNum(); // 如果不是Oracle数据库，调用父类方法返回默认的线程数配置
  } // 方法结束

  @Override // 重写父类方法，判断是否支持并行DDL操作
  protected boolean isParallelDdlSupported() { // 判断是否支持并行DDL（数据定义语言）操作方法，针对不支持并行DDL的数据库返回false
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 检查当前数据库引擎是否为YugabyteDB，YugabyteDB在某些版本中存在并行DDL的已知问题
      return false; // 如果是YugabyteDB数据库，返回false表示不支持并行DDL操作
    } // 条件判断结束
    return super.isParallelDdlSupported(); // 如果不是YugabyteDB数据库，调用父类方法返回默认的并行DDL支持状态
  } // 方法结束

  // TODO: Remove this once https://github.com/yugabyte/yugabyte-db/issues/22140 is fixed and the
  //       fix is released. // TODO注释：待YugabyteDB修复问题22140后移除此方法
  @SuppressWarnings("unused") // 抑制未使用警告，虽然此方法当前未被调用，但保留用于未来可能的调试或测试目的
  private boolean isYugabyteDb() { // 判断是否为YugabyteDB数据库的私有辅助方法，用于测试环境检测
    return JdbcTestUtils.isYugabyte(rdbEngine); // 调用JdbcTestUtils工具类检查当前数据库引擎是否为YugabyteDB，返回布尔值结果
  } // 方法结束

  @Override // 重写父类方法，生成随机值的列对象
  protected Column<?> getColumnWithRandomValue( // 获取包含随机值的列对象方法，根据指定的列名和数据类型生成相应的随机值，针对不同数据库引擎做特殊处理
      Random random, String columnName, DataType dataType) { // 参数：random-随机数生成器，columnName-列名称，dataType-数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 检查当前数据库引擎是否为Oracle，Oracle对DOUBLE类型的随机值生成有特殊要求
      if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // 如果是Oracle的DOUBLE类型，调用专门的工具方法生成符合Oracle要求的随机DOUBLE值
      } // 内层条件判断结束
    } // 外层条件判断结束
    return super.getColumnWithRandomValue(random, columnName, dataType); // 如果不是Oracle或不是DOUBLE类型，调用父类方法使用默认的随机值生成逻辑
  } // 方法结束

  @Override // 重写父类方法，生成最小值的列对象
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取包含最小值的列对象方法，根据指定的列名和数据类型生成相应的最小值，针对不同数据库引擎的数据类型限制做特殊处理
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 检查当前数据库引擎是否为Oracle，Oracle对DOUBLE类型的最小值有范围限制
      if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
        return JdbcTestUtils.getMinOracleDoubleValue(columnName); // 如果是Oracle的DOUBLE类型，调用专门的工具方法获取符合Oracle要求的最小DOUBLE值
      } // 内层条件判断结束
    } // 外层条件判断结束
    if (JdbcTestUtils.isDb2(rdbEngine)) { // 检查当前数据库引擎是否为DB2，DB2对FLOAT和DOUBLE类型的最小值有特殊限制
      if (dataType == DataType.FLOAT) { // 检查数据类型是否为FLOAT类型
        return JdbcTestUtils.getMinDb2FloatValue(columnName); // 如果是DB2的FLOAT类型，调用专门的工具方法获取符合DB2要求的最小FLOAT值
      } // 内层条件判断结束
      if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
        return JdbcTestUtils.getMinDb2DoubleValue(columnName); // 如果是DB2的DOUBLE类型，调用专门的工具方法获取符合DB2要求的最小DOUBLE值
      } // 内层条件判断结束
    } // 外层条件判断结束
    return super.getColumnWithMinValue(columnName, dataType); // 如果不是特殊数据库或特殊数据类型，调用父类方法使用默认的最小值生成逻辑
  } // 方法结束

  @Override // 重写父类方法，生成最大值的列对象
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取包含最大值的列对象方法，根据指定的列名和数据类型生成相应的最大值，针对不同数据库引擎的数据类型限制做特殊处理
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 检查当前数据库引擎是否为Oracle，Oracle对DOUBLE类型的最大值有范围限制
      if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
        return JdbcTestUtils.getMaxOracleDoubleValue(columnName); // 如果是Oracle的DOUBLE类型，调用专门的工具方法获取符合Oracle要求的最大DOUBLE值
      } // 内层条件判断结束
    } // 外层条件判断结束
    if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 检查当前数据库引擎是否为SQL Server，SQL Server对TEXT类型的最大值有长度限制
      if (dataType == DataType.TEXT) { // 检查数据类型是否为TEXT类型
        return JdbcTestUtils.getMaxSqlServerTextValue(columnName); // 如果是SQL Server的TEXT类型，调用专门的工具方法获取符合SQL Server要求的最大TEXT值
      } // 内层条件判断结束
    } // 外层条件判断结束
    return super.getColumnWithMaxValue(columnName, dataType); // 如果不是特殊数据库或特殊数据类型，调用父类方法使用默认的最大值生成逻辑
  } // 方法结束

  @Override // 重写父类方法，过滤支持的数据类型列表
  protected List<DataType> getDataTypes() { // 获取支持的数据类型列表方法，根据当前数据库引擎的限制过滤掉不支持的数据类型，确保测试使用的数据类型与数据库兼容
    // TIMESTAMP WITH TIME ZONE type cannot be used as a primary key in Oracle // 注释说明：带时区的时间戳类型在Oracle中不能用作主键
    // BLOB type cannot be used as a clustering key in Db2 // 注释说明：BLOB类型在DB2中不能用作聚簇键
    return JdbcTestUtils.filterDataTypes( // 调用JdbcTestUtils工具类的数据类型过滤方法，根据数据库引擎规则过滤数据类型
        super.getDataTypes(), // 首先获取父类提供的默认数据类型列表作为基础
        rdbEngine, // 传入当前数据库引擎策略对象，用于判断数据库类型
        ImmutableMap.of( // 创建不可变映射，定义各数据库引擎需要过滤掉的数据类型
            RdbEngineOracle.class, // Oracle数据库引擎的类对象作为键
            ImmutableList.of(DataType.TIMESTAMPTZ, DataType.BLOB), // Oracle需要过滤掉的数据类型列表：带时区的时间戳和BLOB类型
            RdbEngineDb2.class, // DB2数据库引擎的类对象作为键
            ImmutableList.of(DataType.BLOB))); // DB2需要过滤掉的数据类型列表：BLOB类型
  } // 方法结束
} // 类定义结束