/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ComparisonChain;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ListMultimap;
import com.google.common.collect.Lists;
import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.api.Scan.Ordering;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.ScanBuilder.BuildableScanAll;
import com.scalar.db.api.ScanBuilder.BuildableScanAllWithOngoingWhereAnd;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.util.TestUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 使用PER_CLASS生命周期,使得测试类实例在所有测试方法之间共享,适用于需要共享状态的场景
public abstract class DistributedStorageCrossPartitionScanIntegrationTestBase { // 分布式存储跨分区扫描集成测试基类,用于测试各种存储后端的跨分区扫描功能,包括条件过滤、排序、限制、投影等功能
  private static final Logger logger = // 日志记录器,用于记录测试过程中的重要信息和异常
      LoggerFactory.getLogger(DistributedStorageCrossPartitionScanIntegrationTestBase.class);

  private static final String TEST_NAME = "storage_cross_part_scan"; // 测试名称,用于标识本次测试
  private static final String NAMESPACE_BASE_NAME = "int_test_" + TEST_NAME + "_"; // 命名空间基础名称,用于创建测试命名空间
  private static final String CONDITION_TEST_TABLE = "condition_test_table"; // 条件测试表名称,用于测试各种条件表达式
  private static final String PARTITION_KEY_NAME = "pk"; // 分区键列名,所有测试表的分区键都使用此名称
  private static final String COL_NAME1 = "c1"; // 第一列列名,用于测试各种数据类型
  private static final String COL_NAME2 = "c2"; // 第二列列名,用于测试各种数据类型
  private static final String COL_NAME3 = "c3"; // 第三列列名,用于测试各种数据类型
  private static final String COL_NAME4 = "c4"; // 第四列列名,用于测试各种数据类型
  private static final String COL_NAME5 = "c5"; // 第五列列名,用于测试各种数据类型
  private static final String COL_NAME6 = "c6"; // 第六列列名,用于测试各种数据类型
  private static final String COL_NAME7 = "c7"; // 第七列列名,用于测试各种数据类型
  private static final String COL_NAME8 = "c8"; // 第八列列名,用于测试各种数据类型
  private static final String COL_NAME9 = "c9"; // 第九列列名,用于测试各种数据类型
  private static final String COL_NAME10 = "c10"; // 第十列列名,用于测试各种数据类型
  private static final String COL_NAME11 = "c11"; // 第十一列列名,用于测试各种数据类型
  private static final int CONDITION_TEST_TABLE_NUM_ROWS = 3; // 条件测试表的行数,用于生成测试数据
  private static final int CONDITION_TEST_PREDICATE_VALUE = 2; // 条件测试的谓词值,用于测试比较操作符
  private static final int FIRST_COLUMN_CARDINALITY = 5; // 第一列的基数,用于生成不重复的测试数据
  private static final int SECOND_COLUMN_CARDINALITY_PER_SAME_FIRST_COLUMN = 20; // 在相同第一列值的情况下,第二列的基数

  private static final int THREAD_NUM = 10; // 并发测试的线程数,用于并行执行测试用例

  private ExecutorService executorService; // 线程池执行器,用于并发执行测试任务
  private long seed; // 随机数种子,用于确保测试的可重复性
  protected ThreadLocal<Random> random; // 线程局部的随机数生成器,确保每个线程有独立的随机数序列

  private DistributedStorage storage; // 分布式存储实例,用于执行数据操作
  private DistributedStorageAdmin admin; // 分布式存储管理实例,用于管理命名空间和表
  private String namespaceBaseName; // 命名空间基础名称,用于创建测试命名空间

  // Key: firstColumnType, Value: secondColumnType // 列类型映射,用于测试不同数据类型的组合
  private ListMultimap<DataType, DataType> columnTypes; // 列类型的多值映射,键为第一列类型,值为第二列类型列表

  @BeforeAll // 在所有测试方法执行前运行一次,用于初始化测试环境
  public void beforeAll() throws Exception { // 初始化测试环境,包括创建线程池、存储实例、命名空间和测试表
    executorService = Executors.newFixedThreadPool(getThreadNum()); // 创建固定大小的线程池,用于并发执行测试
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据测试属性创建存储工厂
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理实例
    storage = factory.getStorage(); // 从工厂获取存储实例
    namespaceBaseName = getNamespaceBaseName(); // 获取命名空间基础名称
    columnTypes = getColumnTypes(); // 获取所有需要测试的列类型组合
    createTableForConditionTests(); // 创建条件测试表
    createTablesForOrderingTests(); // 创建排序测试表
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机数种子
    System.out.println("The seed used in the cross-partition scan integration test is " + seed); // 输出随机数种子,便于复现问题
    random = ThreadLocal.withInitial(Random::new); // 创建线程局部的随机数生成器,每个线程使用相同的种子初始化
  }

  protected abstract Properties getProperties(String testName); // 抽象方法,由子类实现,返回测试所需的配置属性

  protected String getNamespaceBaseName() { // 获取命名空间基础名称,子类可以覆盖此方法自定义命名空间名称
    return NAMESPACE_BASE_NAME; // 返回默认的命名空间基础名称
  }

  protected Map<String, String> getCreationOptions() { // 获取创建表时的选项,子类可以覆盖此方法提供特定的创建选项
    return Collections.emptyMap(); // 返回空的选项映射,表示使用默认选项
  }

  protected int getThreadNum() { // 获取并发测试的线程数,子类可以覆盖此方法调整并发度
    return THREAD_NUM; // 返回默认的线程数
  }

  protected Column<?> getRandomColumn(Random random, String columnName, DataType dataType) { // 生成具有随机值的列,用于创建测试数据
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType); // 使用工具类生成指定类型的随机列
  }

  private String getNamespaceName() { // 获取条件测试表的命名空间名称
    return namespaceBaseName; // 返回基础命名空间名称
  }

  private String getNamespaceName(DataType firstColumnType) { // 根据第一列类型获取命名空间名称,用于隔离不同数据类型的测试
    return namespaceBaseName + firstColumnType; // 将列类型追加到基础命名空间名称后
  }

  protected boolean isParallelDdlSupported() { // 判断是否支持并发的DDL操作,子类可以覆盖此方法
    return true; // 默认返回true,表示支持并行DDL
  }

  private void createTableForConditionTests() throws ExecutionException { // 创建条件测试表,包含各种数据类型的列
    TableMetadata.Builder tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(PARTITION_KEY_NAME, DataType.INT) // 添加分区键列,类型为INT
            .addColumn(COL_NAME1, DataType.INT) // 添加第一列,类型为INT
            .addColumn(COL_NAME2, DataType.BIGINT) // 添加第二列,类型为BIGINT
            .addColumn(COL_NAME3, DataType.FLOAT) // 添加第三列,类型为FLOAT
            .addColumn(COL_NAME4, DataType.DOUBLE) // 添加第四列,类型为DOUBLE
            .addColumn(COL_NAME5, DataType.TEXT) // 添加第五列,类型为TEXT
            .addColumn(COL_NAME6, DataType.BOOLEAN) // 添加第六列,类型为BOOLEAN
            .addColumn(COL_NAME7, DataType.DATE) // 添加第七列,类型为DATE
            .addColumn(COL_NAME8, DataType.TIME) // 添加第八列,类型为TIME
            .addColumn(COL_NAME9, DataType.TIMESTAMPTZ) // 添加第九列,类型为TIMESTAMPTZ(带时区的时间戳)
            .addPartitionKey(PARTITION_KEY_NAME); // 设置分区键
    if (isTimestampTypeSupported()) { // 如果支持TIMESTAMP类型
      tableMetadata.addColumn(COL_NAME10, DataType.TIMESTAMP); // 添加第十列,类型为TIMESTAMP(不带时区)
    }
    tableMetadata.addColumn(COL_NAME11, DataType.BLOB); // 添加第十一列,类型为BLOB(二进制大对象)

    Map<String, String> options = getCreationOptions(); // 获取创建选项
    admin.createNamespace(getNamespaceName(), true, options); // 创建命名空间,true表示如果已存在则不报错
    admin.createTable( // 创建表
        getNamespaceName(), CONDITION_TEST_TABLE, tableMetadata.build(), true, options); // 使用构建的元数据创建表,true表示如果已存在则不报错
  }

  private void createTablesForOrderingTests() // 创建排序测试表,为每种数据类型组合创建单独的表
      throws java.util.concurrent.ExecutionException, InterruptedException {
    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表

    Map<String, String> options = getCreationOptions(); // 获取创建选项
    for (DataType firstColumnType : columnTypes.keySet()) { // 遍历所有第一列类型
      Callable<Void> testCallable = // 为每种第一列类型创建一个可调用任务
          () -> {
            admin.createNamespace(getNamespaceName(firstColumnType), true, options); // 创建对应的命名空间
            for (DataType secondColumnType : columnTypes.get(firstColumnType)) { // 遍历该第一列类型对应的所有第二列类型
              createTable(firstColumnType, secondColumnType, options); // 创建对应的表
            }
            return null; // 任务完成,返回null
          };
      testCallables.add(testCallable); // 将任务添加到列表
    }

    executeDdls(testCallables); // 执行所有DDL操作
  }

  private void createTable( // 创建排序测试表,包含分区键和两个数据列
      DataType firstColumnType, DataType secondColumnType, Map<String, String> options)
      throws ExecutionException {
    admin.createTable( // 创建表
        getNamespaceName(firstColumnType), // 使用对应的命名空间
        getTableName(firstColumnType, secondColumnType), // 生成表名
        TableMetadata.newBuilder() // 构建表元数据
            .addColumn(PARTITION_KEY_NAME, DataType.INT) // 添加分区键列
            .addColumn(COL_NAME1, firstColumnType) // 添加第一列,使用指定的数据类型
            .addColumn(COL_NAME2, secondColumnType) // 添加第二列,使用指定的数据类型
            .addPartitionKey(PARTITION_KEY_NAME) // 设置分区键
            .build(),
        true, // 如果表已存在则不报错
        options); // 使用指定的创建选项
  }

  private String getTableName(DataType firstColumnType, DataType secondColumnType) { // 根据列类型生成表名
    return String.join("_", firstColumnType.toString(), secondColumnType.toString()); // 使用下划线连接两个列类型名称
  }

  private ListMultimap<DataType, DataType> getColumnTypes() { // 获取所有需要测试的列类型组合
    List<DataType> dataTypes = Lists.newArrayList(DataType.values()); // 获取所有数据类型
    if (!isTimestampTypeSupported()) { // 如果不支持TIMESTAMP类型
      dataTypes.remove(DataType.TIMESTAMP); // 从列表中移除TIMESTAMP类型
    }
    ListMultimap<DataType, DataType> columnTypes = ArrayListMultimap.create(); // 创建多值映射
    for (DataType firstColumnType : dataTypes) { // 遍历所有数据类型作为第一列类型
      for (DataType secondColumnType : dataTypes) { // 遍历所有数据类型作为第二列类型
        columnTypes.put(firstColumnType, secondColumnType); // 将组合添加到映射中
      }
    }
    return columnTypes; // 返回所有列类型组合
  }

  private void prepareRecords() { // 准备条件测试记录,向测试表中插入测试数据
    IntStream.range(1, CONDITION_TEST_TABLE_NUM_ROWS + 1) // 生成从1到表行数的整数流
        .forEach( // 对每个整数执行操作
            i -> {
              Key key = Key.ofInt(PARTITION_KEY_NAME, i); // 创建分区键,值为当前整数
              try {
                storage.put(preparePut(key, prepareNonKeyColumns(i))); // 向表中插入一行数据
              } catch (ExecutionException e) {
                throw new RuntimeException("Put data to database failed", e); // 如果插入失败,抛出运行时异常
              }
            });
  }

  private void prepareNullRecords() { // 准备包含NULL值的测试记录,奇数行正常值,偶数行NULL值
    IntStream.range(1, CONDITION_TEST_TABLE_NUM_ROWS + 1) // 生成从1到表行数的整数流
        .forEach( // 对每个整数执行操作
            i -> {
              Key key = Key.ofInt(PARTITION_KEY_NAME, i); // 创建分区键
              try {
                storage.put( // 向表中插入一行数据
                    preparePut(key, i % 2 == 0 ? prepareNullColumns() : prepareNonKeyColumns(i))); // 偶数行使用NULL列,奇数行使用正常值
              } catch (ExecutionException e) {
                throw new RuntimeException("Put data to database failed", e); // 如果插入失败,抛出运行时异常
              }
            });
  }

  private List<Tuple> prepareRecords(DataType firstColumnType, DataType secondColumnType) // 准备排序测试记录,生成具有不重复值的测试数据
      throws ExecutionException {
    List<Tuple> ret = new ArrayList<>(); // 创建返回的元组列表
    List<Put> puts = new ArrayList<>(); // 创建批量插入操作列表

    if (firstColumnType == DataType.BOOLEAN) { // 如果第一列是BOOLEAN类型
      TestUtils.booleanColumns(COL_NAME1) // 获取所有可能的布尔值列
          .forEach( // 对每个布尔值执行操作
              firstColumn ->
                  prepareRecords(firstColumnType, firstColumn, secondColumnType, puts, ret)); // 准备该布尔值对应的记录
    } else { // 如果第一列不是BOOLEAN类型
      Set<Column<?>> columnSet = new HashSet<>(); // 创建列集合,用于去重
      IntStream.range(0, FIRST_COLUMN_CARDINALITY) // 生成指定数量的整数流
          .forEach( // 对每个整数执行操作
              i -> {
                Column<?> firstColumn; // 声明第一列
                while (true) { // 无限循环,直到生成不重复的列值
                  firstColumn = getRandomColumn(random.get(), COL_NAME1, firstColumnType); // 生成随机列值
                  // reject duplication // 拒绝重复值
                  if (!columnSet.contains(firstColumn)) { // 如果该值不重复
                    columnSet.add(firstColumn); // 添加到集合中
                    break; // 退出循环
                  }
                }

                prepareRecords(firstColumnType, firstColumn, secondColumnType, puts, ret); // 准备该列值对应的记录
              });
    }
    try {
      for (Put put : puts) { // 遍历所有插入操作
        storage.put(put); // 执行插入操作
      }
    } catch (ExecutionException e) {
      throw new ExecutionException("Put data to database failed", e); // 如果插入失败,抛出执行异常
    }
    return ret; // 返回生成的元组列表
  }

  private void prepareRecords( // 为指定的第一列值准备记录
      DataType firstColumnType,
      Column<?> firstColumn,
      DataType secondColumnType,
      List<Put> puts,
      List<Tuple> ret) {
    if (secondColumnType == DataType.BOOLEAN) { // 如果第二列是BOOLEAN类型
      TestUtils.booleanColumns(COL_NAME2).stream() // 获取所有可能的布尔值列
          .forEach( // 对每个布尔值执行操作
              secondColumn -> {
                ret.add(new Tuple(firstColumn, secondColumn)); // 将元组添加到结果列表
                puts.add( // 将插入操作添加到列表
                    preparePut( // 准备插入操作
                        Key.ofInt(PARTITION_KEY_NAME, ret.size()), // 使用当前列表大小作为分区键
                        firstColumnType,
                        firstColumn,
                        secondColumnType,
                        secondColumn));
              });
    } else { // 如果第二列不是BOOLEAN类型
      Set<Column<?>> columnSet = new HashSet<>(); // 创建列集合,用于去重
      for (int i = 0; i < SECOND_COLUMN_CARDINALITY_PER_SAME_FIRST_COLUMN; i++) { // 生成指定数量的第二列值
        Column<?> secondColumn; // 声明第二列
        while (true) { // 无限循环,直到生成不重复的列值
          secondColumn = getRandomColumn(random.get(), COL_NAME2, secondColumnType); // 生成随机列值
          // reject duplication // 拒绝重复值
          if (!columnSet.contains(secondColumn)) { // 如果该值不重复
            columnSet.add(secondColumn); // 添加到集合中
            break; // 退出循环
          }
        }

        ret.add(new Tuple(firstColumn, secondColumn)); // 将元组添加到结果列表
        puts.add( // 将插入操作添加到列表
            preparePut( // 准备插入操作
                Key.ofInt(PARTITION_KEY_NAME, ret.size()), // 使用当前列表大小作为分区键
                firstColumnType,
                firstColumn,
                secondColumnType,
                secondColumn));
      }
    }
  }

  private Put preparePut(Key key, List<Column<?>> columns) { // 准备Put操作,用于数据插入
    PutBuilder.Buildable builder = // 创建Put操作构建器
        Put.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .partitionKey(key); // 设置分区键
    columns.forEach(builder::value); // 添加所有列值
    return builder.build(); // 构建Put操作
  }

  private Put preparePut( // 准备Put操作,用于排序测试表的数据插入
      Key key,
      DataType firstColumnType,
      Column<?> firstColumn,
      DataType secondColumnType,
      Column<?> secondColumn) {
    return Put.newBuilder() // 创建Put操作
        .namespace(getNamespaceName(firstColumnType)) // 设置命名空间
        .table(getTableName(firstColumnType, secondColumnType)) // 设置表名
        .partitionKey(key) // 设置分区键
        .value(firstColumn) // 添加第一列值
        .value(secondColumn) // 添加第二列值
        .build(); // 构建Put操作
  }

  private Put preparePut(int key, String text) { // 准备Put操作,用于LIKE条件测试
    return Put.newBuilder() // 创建Put操作
        .namespace(getNamespaceName()) // 设置命名空间
        .table(CONDITION_TEST_TABLE) // 设置表名
        .partitionKey(Key.ofInt(PARTITION_KEY_NAME, key)) // 设置分区键
        .textValue(COL_NAME5, text) // 设置文本列值
        .build(); // 构建Put操作
  }

  protected List<Column<?>> prepareNonKeyColumns(int i) { // 准备非键列,用于生成测试数据
    List<Column<?>> columns = new ArrayList<>(); // 创建列列表
    columns.add(IntColumn.of(COL_NAME1, i)); // 添加INT类型列
    columns.add(BigIntColumn.of(COL_NAME2, i)); // 添加BIGINT类型列
    columns.add(FloatColumn.of(COL_NAME3, i)); // 添加FLOAT类型列
    columns.add(DoubleColumn.of(COL_NAME4, i)); // 添加DOUBLE类型列
    columns.add(TextColumn.of(COL_NAME5, String.valueOf(i))); // 添加TEXT类型列
    columns.add(BooleanColumn.of(COL_NAME6, i % 2 == 0)); // 添加BOOLEAN类型列,偶数为true
    columns.add(DateColumn.of(COL_NAME7, DateColumn.MIN_VALUE.plusDays(i))); // 添加DATE类型列
    columns.add(TimeColumn.of(COL_NAME8, TimeColumn.MIN_VALUE.plusSeconds(i))); // 添加TIME类型列
    columns.add(TimestampTZColumn.of(COL_NAME9, TimestampTZColumn.MIN_VALUE.plusSeconds(i))); // 添加TIMESTAMPTZ类型列
    if (isTimestampTypeSupported()) { // 如果支持TIMESTAMP类型
      columns.add(TimestampColumn.of(COL_NAME10, TimestampColumn.MIN_VALUE.plusSeconds(i))); // 添加TIMESTAMP类型列
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持BLOB列的条件操作
      columns.add(BlobColumn.of(COL_NAME11, String.valueOf(i).getBytes(StandardCharsets.UTF_8))); // 添加BLOB类型列
    }
    return columns; // 返回列列表
  }

  private List<Column<?>> prepareNullColumns() { // 准备NULL值列,用于测试NULL条件
    List<Column<?>> columns = new ArrayList<>(); // 创建列列表
    columns.add(IntColumn.ofNull(COL_NAME1)); // 添加NULL的INT列
    columns.add(BigIntColumn.ofNull(COL_NAME2)); // 添加NULL的BIGINT列
    columns.add(FloatColumn.ofNull(COL_NAME3)); // 添加NULL的FLOAT列
    columns.add(DoubleColumn.ofNull(COL_NAME4)); // 添加NULL的DOUBLE列
    columns.add(TextColumn.ofNull(COL_NAME5)); // 添加NULL的TEXT列
    columns.add(BooleanColumn.ofNull(COL_NAME6)); // 添加NULL的BOOLEAN列
    columns.add(DateColumn.ofNull(COL_NAME7)); // 添加NULL的DATE列
    columns.add(TimeColumn.ofNull(COL_NAME8)); // 添加NULL的TIME列
    columns.add(TimestampTZColumn.ofNull(COL_NAME9)); // 添加NULL的TIMESTAMPTZ列
    if (isTimestampTypeSupported()) { // 如果支持TIMESTAMP类型
      columns.add(TimestampColumn.ofNull(COL_NAME10)); // 添加NULL的TIMESTAMP列
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持BLOB列的条件操作
      columns.add(BlobColumn.ofNull(COL_NAME11)); // 添加NULL的BLOB列
    }
    return columns; // 返回NULL列列表
  }

  private List<Column<?>> prepareAllColumns(int value) { // 准备所有列,包括分区键
    List<Column<?>> columns = prepareNonKeyColumns(value); // 准备非键列
    columns.add(0, IntColumn.of(PARTITION_KEY_NAME, value)); // 在列表开头添加分区键
    // columns.add(0, IntColumn.of(COL_NAME1, value)); // 注释掉的代码,原本是想在开头添加第一列
    return columns; // 返回所有列
  }

  private OrConditionSet prepareOrConditionSet(List<Column<?>> columns) { // 准备OR条件集,用于测试析取范式(DNF)
    return ConditionSetBuilder.orConditionSet( // 创建OR条件集
            columns.stream() // 将列转换为流
                .map(column -> ConditionBuilder.buildConditionalExpression(column, Operator.EQ)) // 将每列转换为等于条件
                .collect(Collectors.toSet())) // 收集为集合
        .build(); // 构建OR条件集
  }

  private AndConditionSet prepareAndConditionSet(List<Column<?>> columns) { // 准备AND条件集,用于测试合取范式(CNF)
    return ConditionSetBuilder.andConditionSet( // 创建AND条件集
            columns.stream() // 将列转换为流
                .map(column -> ConditionBuilder.buildConditionalExpression(column, Operator.EQ)) // 将每列转换为等于条件
                .collect(Collectors.toSet())) // 收集为集合
        .build(); // 构建AND条件集
  }

  private List<Integer> getExpectedResults( // 根据条件操作符和值获取预期的扫描结果
      DataType type, ConditionalExpression.Operator operator, int value) {
    List<Integer> expected = new ArrayList<>(); // 创建预期结果列表

    if (type.equals(DataType.BOOLEAN)) { // 如果是BOOLEAN类型
      return getExpectedResultsForBoolean(operator, value % 2 == 0); // 调用专门的BOOLEAN类型结果计算方法
    }

    switch (operator) { // 根据操作符类型进行不同的处理
      case EQ: // 等于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if (i == value) { // 如果行号等于指定值
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case NE: // 不等于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if (i != value) { // 如果行号不等于指定值
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case GT: // 大于操作符
        for (int i = value + 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 从指定值的下一行开始遍历
          expected.add(i); // 添加到预期结果
        }
        break;
      case GTE: // 大于等于操作符
        for (int i = value; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 从指定值开始遍历
          expected.add(i); // 添加到预期结果
        }
        break;
      case LT: // 小于操作符
        for (int i = 1; i < value; i++) { // 遍历到指定值的前一行
          expected.add(i); // 添加到预期结果
        }
        break;
      case LTE: // 小于等于操作符
        for (int i = 1; i <= value; i++) { // 遍历到指定值
          expected.add(i); // 添加到预期结果
        }
        break;
      default: // 其他操作符
        break;
    }

    return expected; // 返回预期结果
  }

  private List<Integer> getExpectedResultsForBoolean( // 获取BOOLEAN类型的预期结果
      ConditionalExpression.Operator operator, boolean isEven) {
    List<Integer> expected = new ArrayList<>(); // 创建预期结果列表

    switch (operator) { // 根据操作符类型进行不同的处理
      case EQ: // 等于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if ((isEven && i % 2 == 0) || (!isEven && i % 2 != 0)) { // 如果行号符合偶数或奇数条件
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case NE: // 不等于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if ((isEven && i % 2 != 0) || (!isEven && i % 2 == 0)) { // 如果行号不符合偶数或奇数条件
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case GT: // 大于操作符,对于BOOLEAN类型,true > false
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if (!isEven && i % 2 == 0) { // 如果是false值,且行号是偶数
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case GTE: // 大于等于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if (!isEven || i % 2 == 0) { // 如果是false值或行号是偶数
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case LT: // 小于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if (isEven && i % 2 != 0) { // 如果是true值,且行号是奇数
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      case LTE: // 小于等于操作符
        for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
          if (isEven || i % 2 == 0) { // 如果是true值或行号是偶数
            expected.add(i); // 添加到预期结果
          }
        }
        break;
      default: // 其他操作符
        break;
    }

    return expected; // 返回预期结果
  }

  private List<Integer> getExpectedNullResults(Operator operator) { // 获取NULL条件的预期结果
    List<Integer> expected = new ArrayList<>(); // 创建预期结果列表

    for (int i = 1; i <= CONDITION_TEST_TABLE_NUM_ROWS; i++) { // 遍历所有行
      if ((operator.equals(Operator.IS_NULL) && i % 2 == 0) // 如果是IS_NULL操作符且行号是偶数
          || (operator.equals(Operator.IS_NOT_NULL) && i % 2 != 0)) { // 或者是IS_NOT_NULL操作符且行号是奇数
        expected.add(i); // 添加到预期结果
      }
    }

    return expected; // 返回预期结果
  }

  private List<Tuple> getExpectedOrderedResults( // 根据排序顺序获取预期的有序结果
      List<Tuple> tuples, Order firstColumnOrder, Order secondColumnOrder) {
    List<Tuple> ret = new ArrayList<>(tuples); // 复制元组列表
    ret.sort(getTupleComparator(firstColumnOrder, secondColumnOrder)); // 使用比较器对元组进行排序
    return ret; // 返回排序后的列表
  }

  private int getLimit(boolean withLimit, List<Tuple> expected) { // 获取limit值,用于测试limit功能
    int limit = 0; // 初始化limit为0
    if (withLimit && !expected.isEmpty()) { // 如果需要limit且预期结果不为空
      if (expected.size() == 1) { // 如果预期结果只有一行
        limit = 1; // 设置limit为1
      } else { // 如果有多行
        limit = random.get().nextInt(expected.size() - 1) + 1; // 随机生成1到size-1之间的limit值
      }
    }
    return limit; // 返回limit值
  }

  private Ordering prepareOrdering(String column, Ordering.Order order) { // 准备排序条件
    return order.equals(Order.ASC) ? Ordering.asc(column) : Ordering.desc(column); // 根据排序顺序创建升序或降序
  }

  private Scan prepareScan( // 准备扫描操作,用于测试排序功能
      DataType firstColumnType,
      Order firstColumnOrder,
      DataType secondColumnType,
      Order secondColumnOrder,
      int limit) {
    BuildableScanAll builder = // 创建扫描构建器
        Scan.newBuilder()
            .namespace(getNamespaceName(firstColumnType)) // 设置命名空间
            .table(getTableName(firstColumnType, secondColumnType)) // 设置表名
            .all() // 扫描所有列
            .ordering(prepareOrdering(COL_NAME1, firstColumnOrder)) // 设置第一列的排序
            .ordering(prepareOrdering(COL_NAME2, secondColumnOrder)); // 设置第二列的排序
    if (limit > 0) { // 如果limit大于0
      builder.limit(limit); // 设置limit
    }
    return builder.build(); // 构建扫描操作
  }

  private Scan prepareScanWithLike(boolean isLike, String pattern) { // 准备LIKE条件的扫描操作
    LikeExpression condition = // 创建LIKE条件表达式
        isLike
            ? ConditionBuilder.column(COL_NAME5).isLikeText(pattern) // 如果是LIKE,创建IS_LIKE条件
            : ConditionBuilder.column(COL_NAME5).isNotLikeText(pattern); // 否则创建IS_NOT_LIKE条件
    return Scan.newBuilder() // 创建扫描操作
        .namespace(getNamespaceName()) // 设置命名空间
        .table(CONDITION_TEST_TABLE) // 设置表名
        .all() // 扫描所有列
        .where(condition) // 设置WHERE条件
        .build(); // 构建扫描操作
  }

  private Scan prepareScanWithLike(boolean isLike, String pattern, String escape) { // 准备带转义字符的LIKE条件扫描操作
    LikeExpression condition = // 创建LIKE条件表达式
        isLike
            ? ConditionBuilder.column(COL_NAME5).isLikeText(pattern, escape) // 如果是LIKE,创建带转义的IS_LIKE条件
            : ConditionBuilder.column(COL_NAME5).isNotLikeText(pattern, escape); // 否则创建带转义的IS_NOT_LIKE条件
    return Scan.newBuilder() // 创建扫描操作
        .namespace(getNamespaceName()) // 设置命名空间
        .table(CONDITION_TEST_TABLE) // 设置表名
        .all() // 扫描所有列
        .where(condition) // 设置WHERE条件
        .build(); // 构建扫描操作
  }

  private void assertScanResult( // 断言扫描结果,验证实际结果是否符合预期
      List<Result> actualResults, List<Integer> expected, String description) {
    List<Integer> actual = new ArrayList<>(); // 创建实际结果列表
    for (Result actualResult : actualResults) { // 遍历实际结果
      actual.add(actualResult.getInt(PARTITION_KEY_NAME)); // 提取分区键值
    }
    assertThat(actual).describedAs(description).containsExactlyInAnyOrderElementsOf(expected); // 断言实际结果包含所有预期结果,顺序不限
  }

  private void assertOrderedScanResult( // 断言有序扫描结果,验证实际结果是否按预期顺序排列
      List<Result> actualResults, List<Tuple> expected, String description) {
    List<Tuple> actual = new ArrayList<>(); // 创建实际结果列表
    for (Result actualResult : actualResults) { // 遍历实际结果
      assertThat(actualResult.getColumns().containsKey(COL_NAME1)).isTrue(); // 断言结果包含第一列
      assertThat(actualResult.getColumns().containsKey(COL_NAME2)).isTrue(); // 断言结果包含第二列
      actual.add( // 将两列值添加到实际结果
          new Tuple(
              actualResult.getColumns().get(COL_NAME1), actualResult.getColumns().get(COL_NAME2)));
    }
    assertThat(actual).describedAs(description).isEqualTo(expected); // 断言实际结果与预期结果完全一致,包括顺序
  }

  private void assertLimitedScanResult( // 断言有限制的扫描结果,验证limit是否生效
      List<Result> actualResults, List<Integer> expected, int limit, String description) {
    List<Integer> actual = new ArrayList<>(); // 创建实际结果列表
    for (Result actualResult : actualResults) { // 遍历实际结果
      actual.add(actualResult.getInt(PARTITION_KEY_NAME)); // 提取分区键值
    }
    assertThat(actual.size()).describedAs(description).isLessThanOrEqualTo(limit); // 断言实际结果数量不超过limit
    assertThat(actual).describedAs(description).containsAnyElementsOf(expected); // 断言实际结果包含预期结果中的元素
  }

  private void assertProjectedResult( // 断言投影结果,验证只返回了指定的列
      List<Result> actualResults,
      List<Integer> expected,
      List<String> projections,
      String description) {
    List<Integer> actual = new ArrayList<>(); // 创建实际结果列表
    for (Result actualResult : actualResults) { // 遍历实际结果
      assertThat(actualResult.getContainedColumnNames()) // 断言结果包含的列名
          .containsExactlyInAnyOrderElementsOf(projections); // 与投影列表完全一致
      actual.add(actualResult.getInt(PARTITION_KEY_NAME)); // 提取分区键值
    }
    assertThat(actual).describedAs(description).containsExactlyInAnyOrderElementsOf(expected); // 断言实际结果包含所有预期结果
  }

  private String description(Column<?> column, Operator operator) { // 生成测试描述信息
    return String.format("failed with column: %s, operator: %s", column, operator); // 格式化描述字符串
  }

  private String description(Column<?> column, Operator operator, int value) { // 生成带值的测试描述信息
    return description(column, operator) + String.format(", value: %s", value); // 在基础描述上追加值信息
  }

  private String descriptionForLimitTests(Column<?> column, Operator operator, int limit) { // 生成limit测试的描述信息
    return description(column, operator) + String.format(", limit: %s", limit); // 在基础描述上追加limit信息
  }

  private String description( // 生成排序测试的描述信息
      DataType firstColumnType,
      Order firstColumnOrder,
      DataType secondColumnType,
      Order secondColumnOrder,
      boolean withLimit) {
    return String.format( // 格式化描述字符串
        "failed with firstColumnType: %s, firstColumnOrder: %s"
            + ", secondColumnType: %s, secondColumnOrder: %s, withLimit: %b",
        firstColumnType, firstColumnOrder, secondColumnType, secondColumnOrder, withLimit);
  }

  private List<Result> scanAll(Scan scan) throws ExecutionException, IOException { // 执行扫描操作并返回所有结果
    try (Scanner scanner = storage.scan(scan)) { // 创建扫描器
      return scanner.all(); // 返回所有结果
    }
  }

  @BeforeEach // 在每个测试方法执行前运行
  public void setUp() throws Exception { // 设置测试环境,清空测试表
    truncateTable(); // 清空条件测试表
  }

  private void truncateTable() throws ExecutionException { // 清空条件测试表
    admin.truncateTable(getNamespaceName(), CONDITION_TEST_TABLE); // 删除表中的所有数据
  }

  private void truncateTable(DataType firstColumnType, DataType secondColumnType) // 清空排序测试表
      throws ExecutionException {
    admin.truncateTable( // 删除表中的所有数据
        getNamespaceName(firstColumnType), getTableName(firstColumnType, secondColumnType));
  }

  @AfterAll // 在所有测试方法执行后运行一次
  public void afterAll() throws Exception { // 清理测试环境,删除测试表和命名空间
    try {
      dropTablesForOrderingTests(); // 删除排序测试表
    } catch (Exception e) {
      logger.warn("Failed to drop tables for ordering tests", e); // 记录删除失败的警告
    }

    try {
      dropTableForConditionTests(); // 删除条件测试表
    } catch (Exception e) {
      logger.warn("Failed to drop table for condition tests", e); // 记录删除失败的警告
    }

    try {
      if (admin != null) { // 如果admin不为空
        admin.close(); // 关闭admin
      }
    } catch (Exception e) {
      logger.warn("Failed to close admin", e); // 记录关闭失败的警告
    }

    try {
      if (storage != null) { // 如果storage不为空
        storage.close(); // 关闭storage
      }
    } catch (Exception e) {
      logger.warn("Failed to close storage", e); // 记录关闭失败的警告
    }

    try {
      if (executorService != null) { // 如果线程池不为空
        executorService.shutdown(); // 关闭线程池
      }
    } catch (Exception e) {
      logger.warn("Failed to shutdown executor service", e); // 记录关闭失败的警告
    }
  }

  private void dropTableForConditionTests() throws ExecutionException { // 删除条件测试表和命名空间
    admin.dropTable(getNamespaceName(), CONDITION_TEST_TABLE); // 删除表
    admin.dropNamespace(getNamespaceName()); // 删除命名空间
  }

  private void dropTablesForOrderingTests() // 删除所有排序测试表和命名空间
      throws java.util.concurrent.ExecutionException, InterruptedException {
    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表
    for (DataType firstColumnType : columnTypes.keySet()) { // 遍历所有第一列类型
      Callable<Void> testCallable = // 为每种第一列类型创建一个可调用任务
          () -> {
            for (DataType secondColumnType : columnTypes.get(firstColumnType)) { // 遍历该第一列类型对应的所有第二列类型
              admin.dropTable( // 删除表
                  getNamespaceName(firstColumnType),
                  getTableName(firstColumnType, secondColumnType));
            }
            admin.dropNamespace(getNamespaceName(firstColumnType)); // 删除命名空间
            return null; // 任务完成,返回null
          };
      testCallables.add(testCallable); // 将任务添加到列表
    }

    executeDdls(testCallables); // 执行所有DDL操作
  }

  @Test // 测试方法,验证带条件的扫描操作是否返回正确结果
  public void scan_WithCondition_ShouldReturnProperResult() // 测试各种条件操作符(EQ, NE, GT, GTE, LT, LTE)的扫描功能
      throws java.util.concurrent.ExecutionException, InterruptedException {
    prepareRecords(); // 准备测试数据

    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表
    ImmutableList.of(Operator.EQ, Operator.NE, Operator.GT, Operator.GTE, Operator.LT, Operator.LTE) // 创建操作符列表
        .forEach( // 遍历每个操作符
            operator -> {
              for (Column<?> column : prepareAllColumns(CONDITION_TEST_PREDICATE_VALUE)) { // 遍历所有列
                testCallables.add( // 为每个列和操作符组合创建测试任务
                    () -> {
                      scan_WithCondition_ShouldReturnProperResult( // 执行具体的测试
                          column, operator, CONDITION_TEST_PREDICATE_VALUE);
                      return null; // 任务完成,返回null
                    });
              }
            });

    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  @Test // 测试方法,验证带NULL条件的扫描操作是否返回正确结果
  public void scan_WithNullCondition_ShouldReturnProperResult() // 测试IS_NULL和IS_NOT_NULL操作符
      throws java.util.concurrent.ExecutionException, InterruptedException {
    prepareNullRecords(); // 准备包含NULL值的测试数据

    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表
    ImmutableList.of(Operator.IS_NULL, Operator.IS_NOT_NULL) // 创建NULL操作符列表
        .forEach( // 遍历每个操作符
            operator -> {
              for (Column<?> column : prepareNullColumns()) { // 遍历所有NULL列
                testCallables.add( // 为每个列和操作符组合创建测试任务
                    () -> {
                      scan_WithNullCondition_ShouldReturnProperResult(column, operator); // 执行具体的测试
                      return null; // 任务完成,返回null
                    });
              }
            });

    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  private void scan_WithCondition_ShouldReturnProperResult( // 具体的条件扫描测试实现
      Column<?> column, Operator operator, int value) throws IOException, ExecutionException {
    // Arrange // 准备测试数据
    Scan scan = // 创建扫描操作
        Scan.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .all() // 扫描所有列
            .where(ConditionBuilder.buildConditionalExpression(column, operator)) // 设置WHERE条件
            .build(); // 构建扫描操作

    // Act // 执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果

    // Assert // 验证结果
    assertScanResult( // 断言实际结果符合预期
        actual,
        getExpectedResults(column.getDataType(), operator, value), // 获取预期结果
        description(column, operator, value)); // 使用描述信息
  }

  private void scan_WithNullCondition_ShouldReturnProperResult(Column<?> column, Operator operator) // 具体的NULL条件扫描测试实现
      throws IOException, ExecutionException {
    // Arrange // 准备测试数据
    Scan scan = // 创建扫描操作
        Scan.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .all() // 扫描所有列
            .where(ConditionBuilder.buildConditionalExpression(column, operator)) // 设置WHERE条件
            .build(); // 构建扫描操作

    // Act // 执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果

    // Assert // 验证结果
    assertScanResult(actual, getExpectedNullResults(operator), description(column, operator)); // 断言实际结果符合预期
  }

  @ParameterizedTest(name = "column with conditions: {0}") // 参数化测试,测试合取范式(CNF)条件
  @MethodSource("provideColumnsForCNFConditionsTest") // 使用方法源提供测试参数
  public void scan_WithConjunctiveNormalFormConditionsShouldReturnProperResult( // 测试CNF条件: (c1=1 OR c1=2) AND (c2=1 OR c2=2) AND ...
      List<String> columnNamesToTest) throws IOException, ExecutionException {
    // Arrange // 准备测试数据
    prepareRecords(); // 准备测试数据
    BuildableScanAllWithOngoingWhereAnd builder = // 创建扫描构建器
        Scan.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .all() // 扫描所有列
            .where( // 设置WHERE条件
                prepareOrConditionSet( // 创建OR条件集: pk=1 OR pk=2
                    ImmutableList.of(
                        IntColumn.of(PARTITION_KEY_NAME, 1), IntColumn.of(PARTITION_KEY_NAME, 2))));
    Map<String, Column<?>> columns1ByName = // 将第一行的非键列转换为映射
        prepareNonKeyColumns(1).stream().collect(Collectors.toMap(Column::getName, c -> c));
    Map<String, Column<?>> columns2ByName = // 将第二行的非键列转换为映射
        prepareNonKeyColumns(2).stream().collect(Collectors.toMap(Column::getName, c -> c));
    List<OrConditionSet> orConditionSets = // 为每个列创建OR条件集
        columnNamesToTest.stream() // 遍历列名
            .map( // 对每个列名创建OR条件集
                columnName ->
                    prepareOrConditionSet( // 创建OR条件集: column=第一行值 OR column=第二行值
                        ImmutableList.of(
                            columns1ByName.get(columnName), columns2ByName.get(columnName))))
            .collect(Collectors.toList()); // 收集为列表
    orConditionSets.forEach(builder::and); // 将所有OR条件集用AND连接,形成CNF条件

    // Act // 执行扫描操作
    List<Result> actual = scanAll(builder.build()); // 获取实际结果

    // Assert // 验证结果
    assertScanResult( // 断言实际结果符合预期
        actual,
        getExpectedResults(DataType.INT, Operator.LTE, CONDITION_TEST_PREDICATE_VALUE), // 预期结果为pk<=2的行
        "failed with CNF conditions"); // 使用描述信息
  }

  protected Stream<Arguments> provideColumnsForCNFConditionsTest() { // 提供CNF条件测试的参数
    List<String> allColumns = // 获取所有非键列的名称
        prepareNonKeyColumns(0).stream().map(Column::getName).collect(Collectors.toList());

    return Stream.of(Arguments.of(allColumns)); // 返回包含所有列名的参数流
  }

  @Test // 测试方法,验证析取范式(DNF)条件的扫描操作
  public void scan_WithDisjunctiveNormalFormConditionsShouldReturnProperResult() // 测试DNF条件: (c1=1 AND c2=1 AND ...) OR (c1=2 AND c2=2 AND ...)
      throws IOException, ExecutionException {
    // Arrange // 准备测试数据
    prepareRecords(); // 准备测试数据
    Scan scan = // 创建扫描操作
        Scan.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .all() // 扫描所有列
            .where(prepareAndConditionSet(prepareNonKeyColumns(1))) // 设置第一个AND条件集: 第一行的所有列等于对应值
            .or(prepareAndConditionSet(prepareNonKeyColumns(2))) // 设置第二个AND条件集: 第二行的所有列等于对应值
            .build(); // 构建扫描操作

    // Act // 执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果

    // Assert // 验证结果
    assertScanResult( // 断言实际结果符合预期
        actual,
        getExpectedResults(DataType.INT, Operator.LTE, CONDITION_TEST_PREDICATE_VALUE), // 预期结果为pk<=2的行
        "failed with DNF conditions"); // 使用描述信息
  }

  @Test // 测试方法,验证对非主键列排序的扫描操作
  public void scan_WithOrderingForNonPrimaryColumns_ShouldReturnProperResult() // 测试各种数据类型的排序功能,包括升序、降序和limit
      throws java.util.concurrent.ExecutionException, InterruptedException {

    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表
    for (DataType firstColumnType : columnTypes.keySet()) { // 遍历所有第一列类型
      if (firstColumnType == DataType.BLOB && !isOrderingOnBlobColumnSupported()) { // 如果是BLOB类型且不支持排序
        continue; // 跳过
      }
      for (DataType secondColumnType : columnTypes.get(firstColumnType)) { // 遍历该第一列类型对应的所有第二列类型
        if (secondColumnType == DataType.BLOB && !isOrderingOnBlobColumnSupported()) { // 如果是BLOB类型且不支持排序
          continue; // 跳过
        }
        testCallables.add( // 为每种列类型组合创建测试任务
            () -> {
              random.get().setSeed(seed); // 重置随机数种子,确保测试可重复
              truncateTable(firstColumnType, secondColumnType); // 清空对应的测试表
              List<Tuple> tuples = prepareRecords(firstColumnType, secondColumnType); // 准备测试数据
              for (Order firstColumnOrder : Order.values()) { // 遍历所有排序顺序(ASC, DESC)
                for (Order secondColumnOrder : Order.values()) { // 遍历所有排序顺序(ASC, DESC)
                  for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用limit
                    scan_WithOrderingForNonPrimaryColumns_ShouldReturnProperResult( // 执行具体的测试
                        tuples,
                        firstColumnType,
                        firstColumnOrder,
                        secondColumnType,
                        secondColumnOrder,
                        withLimit);
                  }
                }
              }
              return null; // 任务完成,返回null
            });
      }
    }

    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  private void scan_WithOrderingForNonPrimaryColumns_ShouldReturnProperResult( // 具体的排序扫描测试实现
      List<Tuple> tuples,
      DataType firstColumnType,
      Order firstColumnOrder,
      DataType secondColumnType,
      Order secondColumnOrder,
      boolean withLimit)
      throws IOException, ExecutionException {
    // Arrange // 准备测试数据
    List<Tuple> expected = getExpectedOrderedResults(tuples, firstColumnOrder, secondColumnOrder); // 获取预期的有序结果
    int limit = getLimit(withLimit, expected); // 获取limit值
    if (limit > 0) { // 如果limit大于0
      expected = expected.subList(0, limit); // 截取前limit个元素
    }
    Scan scan = // 创建扫描操作
        prepareScan(firstColumnType, firstColumnOrder, secondColumnType, secondColumnOrder, limit);

    // Act // 执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果

    // Assert // 验证结果
    assertOrderedScanResult( // 断言实际结果符合预期
        actual,
        expected,
        description(
            firstColumnType, firstColumnOrder, secondColumnType, secondColumnOrder, withLimit));
  }

  @Test // 测试方法,验证LIKE条件的扫描操作
  public void scan_WithLikeCondition_ShouldReturnProperResult() // 测试LIKE和NOT LIKE操作符,包括通配符和转义字符
      throws ExecutionException, java.util.concurrent.ExecutionException, InterruptedException {
    // Arrange // 准备测试数据
    storage.put(preparePut(1, "@scalar[$]")); // 插入包含@符号的数据
    storage.put(preparePut(2, "@@scalar[$]")); // 插入包含@@符号的数据
    storage.put(preparePut(3, "%scalar[$]")); // 插入包含%通配符的数据
    storage.put(preparePut(4, "_scalar[$]")); // 插入包含_通配符的数据
    storage.put(preparePut(5, "\\scalar[$]")); // 插入包含\转义字符的数据
    storage.put(preparePut(6, "\\\\scalar[$]")); // 插入包含\\的数据
    storage.put(preparePut(7, "scalar$")); // 插入不包含特殊字符的数据

    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表
    testCallables.add( // 测试%通配符匹配任意字符串
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "%scalar[$]"), ImmutableList.of(1, 2, 3, 4, 5, 6), "all");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试_通配符匹配单个字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "_scalar[$]"),
              ImmutableList.of(1, 3, 4, 5),
              "single character");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试使用默认转义字符\转义%
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "\\%scalar[$]"),
              ImmutableList.of(3),
              "escape % with default escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试使用默认转义字符\转义_
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "\\_scalar[$]"),
              ImmutableList.of(4),
              "escape _ with default escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试使用指定转义字符+转义%
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "+%scalar[$]", "+"),
              ImmutableList.of(3),
              "escape % with specified escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试使用指定转义字符+转义_
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "+_scalar[$]", "+"),
              ImmutableList.of(4),
              "escape _ with specified escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试不使用转义字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "\\%scalar[$]", ""),
              ImmutableList.of(5, 6),
              "no escape character");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试不使用转义字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(true, "\\_scalar[$]", ""),
              ImmutableList.of(6),
              "no escape character");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试NOT LIKE和默认转义字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(false, "\\%scalar[$]"),
              ImmutableList.of(1, 2, 4, 5, 6, 7),
              "not like and escape % with default escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试NOT LIKE和默认转义字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(false, "\\_scalar[$]"),
              ImmutableList.of(1, 2, 3, 5, 6, 7),
              "not like and escape _ with default escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试NOT LIKE和指定转义字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(false, "+%scalar[$]", "+"),
              ImmutableList.of(1, 2, 4, 5, 6, 7),
              "not like and escape % with specified escape");
          return null; // 任务完成,返回null
        });
    testCallables.add( // 测试NOT LIKE且不使用转义字符
        () -> {
          scan_WithLikeCondition_ShouldReturnProperResult(
              prepareScanWithLike(false, "\\_scalar[$]", ""),
              ImmutableList.of(1, 2, 3, 4, 5, 7),
              "not like with no escape character");
          return null; // 任务完成,返回null
        });

    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  private void scan_WithLikeCondition_ShouldReturnProperResult( // 具体的LIKE条件扫描测试实现
      Scan scan, List<Integer> expected, String description)
      throws IOException, ExecutionException {
    // Arrange Act // 准备并执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果

    // Assert // 验证结果
    assertScanResult(actual, expected, description); // 断言实际结果符合预期
  }

  @Test // 测试方法,验证带条件和limit的扫描操作
  public void scan_WithConditionAndLimit_ShouldReturnProperResult() // 测试limit功能,验证返回的结果数量不超过limit
      throws java.util.concurrent.ExecutionException, InterruptedException {
    prepareRecords(); // 准备测试数据

    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建可调用任务列表
    IntStream.range(1, CONDITION_TEST_TABLE_NUM_ROWS + 1) // 生成从1到表行数的整数流
        .forEach( // 对每个整数执行操作
            limit -> {
              testCallables.add( // 为每个limit值创建测试任务
                  () -> {
                    scan_WithConditionAndLimit_ShouldReturnProperResult(limit); // 执行具体的测试
                    return null; // 任务完成,返回null
                  });
            });

    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  private void scan_WithConditionAndLimit_ShouldReturnProperResult(int limit) // 具体的条件和limit扫描测试实现
      throws IOException, ExecutionException {
    // Arrange // 准备测试数据
    IntColumn column = IntColumn.of(COL_NAME1, CONDITION_TEST_PREDICATE_VALUE); // 创建条件列
    Scan scan = // 创建扫描操作
        Scan.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .all() // 扫描所有列
            .where(ConditionBuilder.buildConditionalExpression(column, Operator.LTE)) // 设置WHERE条件
            .limit(limit) // 设置limit
            .build(); // 构建扫描操作

    // Act // 执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果

    // Assert // 验证结果
    assertLimitedScanResult( // 断言实际结果符合预期
        actual,
        // expected full (not-limited) results // 预期的完整结果(不限制)
        getExpectedResults(column.getDataType(), Operator.LTE, column.getIntValue()),
        limit,
        descriptionForLimitTests(column, Operator.LTE, limit)); // 使用描述信息
  }

  @Test // 测试方法,验证投影功能的扫描操作
  public void scan_WithConditionButColumnsNotAppearedInProjections_ShouldReturnProjectedResult() // 测试只返回指定的列,验证投影功能
      throws IOException, ExecutionException {
    prepareRecords(); // 准备测试数据
    // Arrange // 准备测试数据
    IntColumn column = IntColumn.of(COL_NAME1, CONDITION_TEST_PREDICATE_VALUE); // 创建条件列
    Scan scan = // 创建扫描操作
        Scan.newBuilder()
            .namespace(getNamespaceName()) // 设置命名空间
            .table(CONDITION_TEST_TABLE) // 设置表名
            .all() // 扫描所有列
            .projections(PARTITION_KEY_NAME, COL_NAME2) // 设置投影,只返回分区键和第二列
            .where(ConditionBuilder.buildConditionalExpression(column, Operator.LTE)) // 设置WHERE条件
            .build(); // 构建扫描操作

    // Act // 执行扫描操作
    List<Result> actual = scanAll(scan); // 获取实际结果
    assertProjectedResult( // 断言实际结果符合预期
        actual,
        getExpectedResults(column.getDataType(), Operator.LTE, column.getIntValue()), // 获取预期结果
        ImmutableList.of(PARTITION_KEY_NAME, COL_NAME2), // 验证只返回了指定的列
        description(column, Operator.LTE)); // 使用描述信息
  }

  private void executeDdls(List<Callable<Void>> ddls) // 执行DDL操作,支持并行和串行两种模式
      throws InterruptedException, java.util.concurrent.ExecutionException {
    if (isParallelDdlSupported()) { // 如果支持并行DDL
      executeInParallel(ddls); // 并行执行DDL操作
    } else { // 否则
      ddls.forEach( // 串行执行每个DDL操作
          ddl -> {
            try {
              ddl.call(); // 调用DDL操作
            } catch (Exception e) {
              throw new RuntimeException(e); // 如果失败,抛出运行时异常
            }
          });
    }
  }

  private void executeInParallel(List<Callable<Void>> testCallables) // 并行执行测试任务
      throws InterruptedException, java.util.concurrent.ExecutionException {
    List<Future<Void>> futures = executorService.invokeAll(testCallables); // 提交所有任务到线程池
    for (Future<Void> future : futures) { // 遍历所有Future
      future.get(); // 等待任务完成,如果任务失败会抛出异常
    }
  }

  private Comparator<Tuple> getTupleComparator(Order firstColumnOrder, Order secondColumnOrder) { // 获取元组比较器,用于排序
    return (l, r) -> // 创建比较器
        ComparisonChain.start() // 开始比较链
            .compare( // 比较第一列
                l.first,
                r.first,
                firstColumnOrder == Order.ASC // 根据排序顺序决定使用自然顺序还是逆序
                    ? com.google.common.collect.Ordering.natural() // 升序使用自然顺序
                    : com.google.common.collect.Ordering.natural().reverse()) // 降序使用逆序
            .compare( // 比较第二列
                l.second,
                r.second,
                secondColumnOrder == Order.ASC // 根据排序顺序决定使用自然顺序还是逆序
                    ? com.google.common.collect.Ordering.natural() // 升序使用自然顺序
                    : com.google.common.collect.Ordering.natural().reverse()) // 降序使用逆序
            .result(); // 返回比较结果
  }

  private static class Tuple implements Comparable<Tuple> { // 元组类,用于存储两个列值并支持比较
    @Nonnull public final Column<?> first; // 第一列值,非空且不可变
    @Nonnull public final Column<?> second; // 第二列值,非空且不可变

    public Tuple(Column<?> first, Column<?> second) { // 构造函数
      checkNotNull(first); // 检查第一列不为空
      checkNotNull(second); // 检查第二列不为空
      this.first = first; // 设置第一列值
      this.second = second; // 设置第二列值
    }

    @Override
    public int compareTo(Tuple o) { // 实现Comparable接口,用于自然排序
      return ComparisonChain.start().compare(first, o.first).compare(second, o.second).result(); // 先比较第一列,再比较第二列
    }

    @Override
    public boolean equals(Object o) { // 重写equals方法
      if (this == o) { // 如果是同一个对象
        return true; // 返回true
      }
      if (!(o instanceof Tuple)) { // 如果不是Tuple类型
        return false; // 返回false
      }
      Tuple other = (Tuple) o; // 转换为Tuple类型
      return first.equals(other.first) && second.equals(other.second); // 比较两列是否都相等
    }

    @Override
    public int hashCode() { // 重写hashCode方法
      return Objects.hash(first, second); // 使用两列的哈希值生成对象的哈希值
    }

    @Override
    public String toString() { // 重写toString方法
      return "Tuple{" + "first=" + first + ", second=" + second + '}'; // 返回元组的字符串表示
    }
  }

  protected boolean isTimestampTypeSupported() { // 判断是否支持TIMESTAMP类型,子类可以覆盖此方法
    return true; // 默认返回true,表示支持
  }

  protected boolean isOrderingOnBlobColumnSupported() { // 判断是否支持对BLOB列排序,子类可以覆盖此方法
    return true; // 默认返回true,表示支持
  }

  protected boolean isConditionOnBlobColumnSupported() { // 判断是否支持对BLOB列进行条件操作,子类可以覆盖此方法
    return true; // 默认返回true,表示支持
  }
}