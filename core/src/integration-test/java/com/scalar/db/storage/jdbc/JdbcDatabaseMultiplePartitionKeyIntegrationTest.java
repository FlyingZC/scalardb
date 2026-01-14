package com.scalar.db.storage.jdbc;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.api.DistributedStorageMultiplePartitionKeyIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import java.util.List;
import java.util.Properties;
import java.util.Random;

public class JdbcDatabaseMultiplePartitionKeyIntegrationTest // JDBC数据库多分区键集成测试类，继承自分布式存储多分区键集成测试基类，用于测试JDBC存储实现中多分区键场景的各种操作
    extends DistributedStorageMultiplePartitionKeyIntegrationTestBase {

  @LazyInit private RdbEngineStrategy rdbEngine; // 延迟初始化的关系型数据库引擎策略对象，用于识别当前使用的具体数据库类型（如Oracle、MySQL、PostgreSQL等），以便针对不同数据库进行特殊处理

  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性方法，根据测试名称返回JDBC连接所需的配置属性，同时初始化RDB引擎策略
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境工具类获取测试名称对应的配置属性对象
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JDBC配置对象，用于解析数据库连接参数
    rdbEngine = RdbEngineFactory.create(config); // 根据JDBC配置创建对应的RDB引擎策略实例，用于后续判断数据库类型
    return properties; // 返回获取到的配置属性对象
  }

  @Override
  protected int getThreadNum() { // 获取并发测试线程数方法，针对不同数据库返回不同的线程数以避免并发问题
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      return 1; // Oracle数据库在多分区键测试中存在并发限制，返回1表示单线程执行
    }
    return super.getThreadNum(); // 对于其他数据库，调用父类方法获取默认的线程数
  }

  @Override
  protected boolean isParallelDdlSupported() { // 判断是否支持并行DDL操作方法，不同数据库对并行DDL的支持程度不同
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前数据库引擎是否为YugabyteDB数据库
      return false; // YugabyteDB不支持并行DDL操作，返回false
    }
    return super.isParallelDdlSupported(); // 对于其他数据库，调用父类方法判断是否支持并行DDL
  }

  @Override
  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列方法，为指定的数据类型生成随机值列，针对不同数据库的特殊限制进行调整
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE双精度浮点型
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // Oracle对DOUBLE类型有特殊限制，使用专门的工具方法生成符合Oracle要求的随机DOUBLE值
      }
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于其他情况，调用父类方法生成随机值列
  }

  @Override
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列方法，为指定的数据类型生成最小值列，针对不同数据库的数值范围限制进行调整
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE双精度浮点型
        return JdbcTestUtils.getMinOracleDoubleValue(columnName); // Oracle对DOUBLE类型的数值范围有特殊限制，使用专门的工具方法获取符合Oracle要求的最小DOUBLE值
      }
    }
    if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为DB2数据库
      if (dataType == DataType.FLOAT) { // 判断数据类型是否为FLOAT单精度浮点型
        return JdbcTestUtils.getMinDb2FloatValue(columnName); // DB2对FLOAT类型的数值范围有特殊限制，使用专门的工具方法获取符合DB2要求的最小FLOAT值
      }
      if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE双精度浮点型
        return JdbcTestUtils.getMinDb2DoubleValue(columnName); // DB2对DOUBLE类型的数值范围有特殊限制，使用专门的工具方法获取符合DB2要求的最小DOUBLE值
      }
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于其他情况，调用父类方法生成最小值列
  }

  @Override
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列方法，为指定的数据类型生成最大值列，针对不同数据库的数值范围限制进行调整
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE双精度浮点型
        return JdbcTestUtils.getMaxOracleDoubleValue(columnName); // Oracle对DOUBLE类型的数值范围有特殊限制，使用专门的工具方法获取符合Oracle要求的最大DOUBLE值
      }
    }
    if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为SQL Server数据库
      if (dataType == DataType.TEXT) { // 判断数据类型是否为TEXT文本类型
        return JdbcTestUtils.getMaxSqlServerTextValue(columnName); // SQL Server对TEXT类型的长度有特殊限制，使用专门的工具方法获取符合SQL Server要求的最大TEXT值
      }
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于其他情况，调用父类方法生成最大值列
  }

  @Override
  protected List<DataType> getDataTypes() { // 获取支持的数据类型列表方法，根据不同数据库对分区键数据类型的限制进行过滤
    // TIMESTAMP WITH TIME ZONE type cannot be used as a primary key in Oracle // Oracle数据库不支持带时区的时间戳类型作为主键
    // FLOAT and DOUBLE types cannot be used as partition key in Yugabyte // Yugabyte数据库不支持FLOAT和DOUBLE类型作为分区键
    // BLOB type cannot be used as a partition key in Db2 // DB2数据库不支持BLOB类型作为分区键
    return JdbcTestUtils.filterDataTypes( // 调用JDBC测试工具类的数据类型过滤方法，根据不同数据库的限制过滤数据类型
        super.getDataTypes(), // 获取父类定义的所有数据类型列表作为基础数据
        rdbEngine, // 传入当前RDB引擎策略对象，用于判断数据库类型
        ImmutableMap.of( // 创建不可变映射，定义各数据库不支持的数据类型列表
            RdbEngineOracle.class, // Oracle数据库的引擎类
            ImmutableList.of(DataType.TIMESTAMPTZ, DataType.BLOB), // Oracle不支持的数据类型：带时区的时间戳和BLOB
            RdbEngineYugabyte.class, // Yugabyte数据库的引擎类
            ImmutableList.of(DataType.FLOAT, DataType.DOUBLE), // Yugabyte不支持的数据类型：FLOAT和DOUBLE
            RdbEngineDb2.class, // DB2数据库的引擎类
            ImmutableList.of(DataType.BLOB))); // DB2不支持的数据类型：BLOB
  }
}