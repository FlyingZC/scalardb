package com.scalar.db.storage.jdbc;

import com.scalar.db.api.DistributedStorageCrossPartitionScanIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

public class JdbcDatabaseCrossPartitionScanIntegrationTest
    extends DistributedStorageCrossPartitionScanIntegrationTestBase { // JDBC数据库跨分区扫描集成测试类，用于测试JDBC存储实现下的跨分区扫描功能，继承自基础测试类以复用通用测试逻辑

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于根据不同的数据库类型（如Oracle、MySQL、PostgreSQL等）执行特定于数据库的操作和判断

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称加载JDBC环境配置并初始化数据库引擎策略
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取测试名称对应的属性配置
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用属性配置创建JdbcConfig对象
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建对应的RdbEngineStrategy实例，用于后续判断数据库类型
    return JdbcEnv.getProperties(testName); // 返回属性配置供测试使用
  }

  @Override
  protected int getThreadNum() { // 获取测试线程数方法，根据数据库类型返回合适的线程数
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      return 1; // 返回1，因为Oracle在并发测试中可能存在问题，使用单线程执行
    }
    return super.getThreadNum(); // 其他数据库调用父类方法获取默认线程数
  }

  @Override
  protected Column<?> getRandomColumn(Random random, String columnName, DataType dataType) { // 生成随机列值方法，根据数据库类型和数据类型生成合适的随机值
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // 使用Oracle特定的DOUBLE随机值生成方法，因为Oracle对DOUBLE的处理有特殊限制
      }
    }
    return super.getRandomColumn(random, columnName, dataType); // 其他情况调用父类的默认随机列值生成方法
  }

  @Override
  protected boolean isParallelDdlSupported() { // 判断是否支持并行DDL操作方法
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 如果是Yugabyte数据库
      return false; // 返回false，因为Yugabyte不支持并行DDL操作
    }
    return super.isParallelDdlSupported(); // 其他数据库调用父类方法判断
  }

  @Override
  protected Stream<Arguments> provideColumnsForCNFConditionsTest() { // 为CNF（合取范式）条件测试提供列参数流方法，根据数据库类型调整测试列的数量以避免查询过大
    List<String> allColumnNames =
        prepareNonKeyColumns(0).stream().map(Column::getName).collect(Collectors.toList()); // 准备所有非键列的名称列表

    if ((JdbcTestUtils.isOracle(rdbEngine)
        || JdbcTestUtils.isSqlServer(rdbEngine)
        || JdbcTestUtils.isSqlite(rdbEngine))) { // 如果是Oracle、SQLServer或SQLite数据库
      // Oracle, SQLServer and SQLite do not support having too many conditions as CNF because it
      // is converted internally to a query with conditions in DNF which can be too large for the
      // storage to process.
      // Oracle、SQLServer和SQLite不支持过多的CNF条件，因为内部会转换为DNF（析取范式）条件的查询，这对存储来说可能过大而无法处理
      // So we split the columns into two parts randomly to split the test into two executions
      // 因此我们将列随机分成两部分，将测试拆分为两次执行
      Collections.shuffle(allColumnNames, random.get()); // 随机打乱列名列表的顺序
      return Stream.of( // 返回包含两个参数的流，每个参数包含一半的列名
          Arguments.of(allColumnNames.subList(0, allColumnNames.size() / 2)), // 前半部分列名
          Arguments.of(allColumnNames.subList(allColumnNames.size() / 2, allColumnNames.size()))); // 后半部分列名
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果是DB2数据库
      // Db2 requires an even smaller number of conditions to be able to process the query so we
      // split the conditions into 3 parts
      // DB2需要更少的条件才能处理查询，因此我们将条件分成三部分
      Collections.shuffle(allColumnNames, random.get()); // 随机打乱列名列表的顺序
      return Stream.of( // 返回包含三个参数的流，每个参数包含三分之一的列名
          Arguments.of(allColumnNames.subList(0, allColumnNames.size() / 3)), // 第一部分列名
          Arguments.of(
              allColumnNames.subList(allColumnNames.size() / 3, allColumnNames.size() / 3 * 2)), // 第二部分列名
          Arguments.of(
              allColumnNames.subList(allColumnNames.size() / 3 * 2, allColumnNames.size()))); // 第三部分列名
    }
    return Stream.of(Arguments.of(allColumnNames)); // 其他数据库返回包含所有列名的参数流
  }

  @Override
  protected boolean isOrderingOnBlobColumnSupported() { // 判断是否支持对BLOB列进行排序操作方法
    return !(JdbcTestUtils.isDb2(rdbEngine) || JdbcTestUtils.isOracle(rdbEngine)); // DB2和Oracle不支持BLOB列排序，其他数据库支持
  }

  @Override
  protected boolean isConditionOnBlobColumnSupported() { // 判断是否支持在BLOB列上设置条件方法
    return !JdbcTestUtils.isOracle(rdbEngine); // Oracle不支持在BLOB列上设置条件，其他数据库支持
  }
}
