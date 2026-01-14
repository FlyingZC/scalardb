package com.scalar.db.storage.jdbc;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.DistributedStorageSinglePartitionKeyIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import java.util.List;
import java.util.Properties;
import java.util.Random;

public class JdbcDatabaseSinglePartitionKeyIntegrationTest // JDBC数据库单分区键集成测试类，用于测试JDBC存储实现的单分区键功能，继承自基础测试类以复用测试逻辑
    extends DistributedStorageSinglePartitionKeyIntegrationTestBase {

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于根据不同的数据库类型（如Oracle、MySQL、PostgreSQL等）执行特定的数据库操作和兼容性处理

  @Override
  protected Properties getProperties(String testName) { // 获取测试所需的数据库配置属性，参数testName用于标识测试名称以便加载对应的配置
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv环境配置中获取指定测试名称的数据库属性配置
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用获取的属性创建JdbcConfig配置对象，封装数据库连接等配置信息
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建对应的RdbEngineStrategy实例，用于适配不同数据库引擎的特性
    return properties; // 返回获取到的数据库属性配置
  }

  @Override
  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列对象，用于生成测试数据，参数包括随机数生成器、列名和数据类型
      Random random, String columnName, DataType dataType) {
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // 返回Oracle兼容的随机DOUBLE值，避免Oracle对DOUBLE类型的特殊限制
      }
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非Oracle数据库或非DOUBLE类型，调用父类方法获取随机值
  }

  @Override
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列对象，用于测试边界条件，参数包括列名和数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getMinOracleDoubleValue(columnName); // 返回Oracle兼容的DOUBLE最小值，避免超出Oracle的数值范围
      }
    }
    if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为IBM DB2数据库
      if (dataType == DataType.FLOAT) { // 如果数据类型为FLOAT类型
        return JdbcTestUtils.getMinDb2FloatValue(columnName); // 返回DB2兼容的FLOAT最小值
      }
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getMinDb2DoubleValue(columnName); // 返回DB2兼容的DOUBLE最小值
      }
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于非Oracle和DB2数据库或非特殊类型，调用父类方法获取最小值
  }

  @Override
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列对象，用于测试边界条件，参数包括列名和数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      if (dataType == DataType.DOUBLE) { // 如果数据类型为DOUBLE类型
        return JdbcTestUtils.getMaxOracleDoubleValue(columnName); // 返回Oracle兼容的DOUBLE最大值，避免超出Oracle的数值范围
      }
    }
    if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为SQL Server数据库
      if (dataType == DataType.TEXT) { // 如果数据类型为TEXT类型
        return JdbcTestUtils.getMaxSqlServerTextValue(columnName); // 返回SQL Server兼容的TEXT最大值，避免超出SQL Server的TEXT长度限制
      }
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于非Oracle和SQL Server数据库或非特殊类型，调用父类方法获取最大值
  }

  @Override
  protected List<DataType> getPartitionKeyTypes() { // 获取支持的分区键数据类型列表，用于过滤掉特定数据库不支持作为分区键的数据类型
    // TIMESTAMP WITH TIME ZONE type cannot be used as a primary key in Oracle // Oracle数据库不支持带时区的时间戳类型作为主键
    // FLOAT and DOUBLE types cannot be used as partition key in Yugabyte // Yugabyte数据库不支持FLOAT和DOUBLE类型作为分区键
    // BLOB type cannot be used as a partition key in Db2 // DB2数据库不支持BLOB类型作为分区键
    return JdbcTestUtils.filterDataTypes( // 调用工具方法过滤数据类型，根据不同数据库引擎的限制排除不支持的数据类型
        super.getPartitionKeyTypes(), // 获取父类定义的基础数据类型列表
        rdbEngine, // 传入当前数据库引擎策略对象
        ImmutableMap.of( // 创建不可变映射，定义各数据库引擎不支持的数据类型列表
            RdbEngineOracle.class, // Oracle数据库引擎类
            ImmutableList.of(DataType.TIMESTAMPTZ, DataType.BLOB), // Oracle不支持带时区时间戳和BLOB类型
            RdbEngineYugabyte.class, // Yugabyte数据库引擎类
            ImmutableList.of(DataType.FLOAT, DataType.DOUBLE), // Yugabyte不支持FLOAT和DOUBLE类型
            RdbEngineDb2.class, // DB2数据库引擎类
            ImmutableList.of(DataType.BLOB))); // DB2不支持BLOB类型
  }
}
