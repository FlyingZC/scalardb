/* // Licensed信息不需要注释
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
package com.scalar.db.api; // 包声明，定义该类所属的包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法，用于测试验证

import com.scalar.db.api.Scan.Ordering.Order; // 导入Scan的Order枚举，表示排序顺序（升序或降序）
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作中的错误
import com.scalar.db.io.Column; // 导入Column类，表示数据库表中的列
import com.scalar.db.io.DataType; // 导入DataType枚举，表示列的数据类型
import com.scalar.db.io.Key; // 导入Key类，表示数据库表的主键
import com.scalar.db.service.StorageFactory; // 导入StorageFactory工厂类，用于创建存储和管理器实例
import com.scalar.db.util.TestUtils; // 导入TestUtils工具类，提供测试辅助方法
import edu.umd.cs.findbugs.annotations.Nullable; // 导入Nullable注解，标记可空参数或返回值
import java.io.IOException; // 导入IO异常类，处理输入输出错误
import java.util.ArrayList; // 导入ArrayList动态数组类
import java.util.Arrays; // 导入Arrays工具类，提供数组操作方法
import java.util.Collections; // 导入Collections工具类，提供集合操作方法
import java.util.HashSet; // 导入HashSet集合类，用于去重
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Objects; // 导入Objects工具类，提供对象操作方法
import java.util.Properties; // 导入Properties类，用于配置属性管理
import java.util.Random; // 导入Random随机数生成器类
import java.util.Set; // 导入Set接口，表示无序不重复集合
import java.util.stream.IntStream; // 导入IntStream接口，提供整数流操作
import org.junit.jupiter.api.AfterAll; // 导入AfterAll注解，标记所有测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入BeforeAll注解，标记所有测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入TestInstance注解，配置测试实例生命周期
import org.slf4j.Logger; // 导入Logger接口，用于日志记录
import org.slf4j.LoggerFactory; // 导入LoggerFactory工厂类，用于创建Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为每个测试类一个实例，允许在BeforeAll和AfterAll中使用实例变量
public abstract class DistributedStorageSingleClusteringKeyScanIntegrationTestBase { // 单一聚类键扫描集成测试基类，用于测试不同数据类型和排序顺序下的扫描功能
  private static final Logger logger = // 创建Logger实例，用于记录测试过程中的日志信息
      LoggerFactory.getLogger(DistributedStorageSingleClusteringKeyScanIntegrationTestBase.class); // 获取当前类的Logger

  private enum OrderingType { // 定义排序类型枚举，用于测试不同的排序场景
    SPECIFIED, // 指定排序，使用聚类键的默认排序顺序
    REVERSED, // 反转排序，使用聚类键的相反排序顺序
    NOTHING, // 不指定排序，使用数据库默认排序
  }

  private static final String TEST_NAME = "storage_single_ckey"; // 测试名称常量，用于标识该测试
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 命名空间常量，用于创建测试专用的命名空间
  private static final String PARTITION_KEY = "pkey"; // 分区键列名常量
  private static final String CLUSTERING_KEY = "ckey"; // 聚类键列名常量
  private static final String COL_NAME = "col"; // 普通列名常量

  private static final int CLUSTERING_KEY_NUM = 20; // 聚类键数量常量，表示每个测试中插入的记录数

  private static final Random random = new Random(); // 随机数生成器实例，用于生成随机测试数据

  private DistributedStorageAdmin admin; // 存储管理器实例，用于创建和删除表、命名空间等管理操作
  private DistributedStorage storage; // 存储实例，用于执行数据的增删改查操作
  private String namespace; // 当前使用的命名空间名称
  private List<DataType> clusteringKeyTypes; // 聚类键数据类型列表，用于测试所有支持的数据类型

  private long seed; // 随机种子，用于保证测试的可重复性

  @BeforeAll // 标记在所有测试方法执行前运行一次
  public void beforeAll() throws Exception { // 测试初始化方法，创建测试所需的所有表和数据
    initialize(TEST_NAME); // 调用子类实现的初始化方法，允许子类进行自定义初始化
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据测试属性创建存储工厂
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理器实例
    namespace = getNamespace(); // 获取测试用的命名空间名称
    clusteringKeyTypes = getClusteringKeyTypes(); // 获取要测试的聚类键数据类型列表
    createTables(); // 创建所有测试所需的表
    storage = factory.getStorage(); // 从工厂获取存储实例
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机种子
    System.out.println( // 输出随机种子，便于调试和复现问题
        "The seed used in the single clustering key scan integration test is " + seed); // 打印随机种子信息
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，由子类覆盖，提供自定义初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现，返回测试所需的配置属性

  protected String getNamespace() { // 获取命名空间名称的默认实现
    return NAMESPACE; // 返回默认的命名空间名称
  }

  protected List<DataType> getClusteringKeyTypes() { // 获取聚类键数据类型列表的默认实现
    return Arrays.asList(DataType.values()); // 返回所有支持的数据类型
  }

  private void createTables() throws ExecutionException { // 创建所有测试表的方法
    Map<String, String> options = getCreationOptions(); // 获取创建表的选项配置
    admin.createNamespace(namespace, true, options); // 创建命名空间，如果已存在则忽略
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序（升序、降序）
        createTable(clusteringKeyType, clusteringOrder, options); // 为每种数据类型和排序顺序组合创建表
      }
    }
  }

  protected Map<String, String> getCreationOptions() { // 获取创建表选项的默认实现
    return Collections.emptyMap(); // 返回空的选项映射，表示使用默认配置
  }

  private void createTable( // 创建单个表的方法
      DataType clusteringKeyType, Order clusteringOrder, Map<String, String> options) // 参数：聚类键数据类型、排序顺序、创建选项
      throws ExecutionException { // 可能抛出执行异常
    admin.createTable( // 调用管理器创建表
        namespace, // 命名空间名称
        getTableName(clusteringKeyType, clusteringOrder), // 表名，由数据类型和排序顺序组成
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(PARTITION_KEY, DataType.INT) // 添加分区键列，类型为INT
            .addColumn(CLUSTERING_KEY, clusteringKeyType) // 添加聚类键列，类型为参数指定的类型
            .addColumn(COL_NAME, DataType.INT) // 添加普通列，类型为INT
            .addPartitionKey(PARTITION_KEY) // 设置分区键
            .addClusteringKey(CLUSTERING_KEY, clusteringOrder) // 设置聚类键及其排序顺序
            .build(), // 完成表元数据构建
        true, // 如果表已存在则忽略
        options); // 传入创建选项
  }

  @AfterAll // 标记在所有测试方法执行后运行一次
  public void afterAll() throws Exception { // 测试清理方法，删除所有创建的表和命名空间，关闭资源
    try { // 尝试执行清理操作
      dropTables(); // 删除所有测试表
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to drop tables", e); // 记录警告日志
    }

    try { // 尝试关闭管理器
      if (admin != null) { // 检查管理器是否已初始化
        admin.close(); // 关闭管理器，释放资源
      }
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to close admin", e); // 记录警告日志
    }

    try { // 尝试关闭存储实例
      if (storage != null) { // 检查存储实例是否已初始化
        storage.close(); // 关闭存储实例，释放资源
      }
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to close storage", e); // 记录警告日志
    }
  }

  private void dropTables() throws ExecutionException { // 删除所有测试表的方法
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        admin.dropTable(namespace, getTableName(clusteringKeyType, clusteringOrder)); // 删除对应的表
      }
    }
    admin.dropNamespace(namespace); // 删除命名空间
  }

  private void truncateTable(DataType clusteringKeyType, Order clusteringOrder) // 清空表数据的方法
      throws ExecutionException { // 可能抛出执行异常
    admin.truncateTable(namespace, getTableName(clusteringKeyType, clusteringOrder)); // 调用管理器清空指定表的所有数据
  }

  private String getTableName(DataType clusteringKeyType, Order clusteringOrder) { // 生成表名的方法
    return clusteringKeyType + "_" + clusteringOrder; // 返回由数据类型和排序顺序组成的表名
  }

  @Test // 标记为测试方法
  public void scan_WithoutClusteringKeyRange_ShouldReturnProperResult() // 测试在无聚类键范围限制下扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子，保证测试可重复

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
          for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
            scan_WithoutClusteringKeyRange_ShouldReturnProperResult( // 调用实际测试方法
                clusteringKeyValues, clusteringKeyType, clusteringOrder, orderingType, withLimit); // 传入测试参数
          }
        }
      }
    }
  }

  private void scan_WithoutClusteringKeyRange_ShouldReturnProperResult( // 无聚类键范围扫描的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    List<Column<?>> expected = // 创建期望结果列表
        getExpected(clusteringKeyValues, null, null, null, null, orderingType); // 根据聚类键值和排序类型计算期望结果

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan(clusteringKeyType, clusteringOrder, null, null, null, null, orderingType, limit); // 根据参数构建扫描操作

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description(clusteringKeyType, clusteringOrder, null, null, orderingType, withLimit)); // 提供描述信息用于失败时的错误提示
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyRange_ShouldReturnProperResult() // 测试在指定聚类键范围下扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean startInclusive : Arrays.asList(true, false)) { // 遍历起始值是否包含
          for (boolean endInclusive : Arrays.asList(true, false)) { // 遍历结束值是否包含
            for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
              for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
                scan_WithClusteringKeyRange_ShouldReturnProperResult( // 调用实际测试方法
                    clusteringKeyValues, // 聚类键值列表
                    clusteringKeyType, // 聚类键数据类型
                    clusteringOrder, // 排序顺序
                    startInclusive, // 起始值是否包含
                    endInclusive, // 结束值是否包含
                    orderingType, // 排序类型
                    withLimit); // 是否使用限制
              }
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyRange_ShouldReturnProperResult( // 带聚类键范围扫描的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean startInclusive, // 起始值是否包含
      boolean endInclusive, // 结束值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> startClusteringKeyValue; // 起始聚类键值
    Column<?> endClusteringKeyValue; // 结束聚类键值
    if (clusteringKeyType == DataType.BOOLEAN) { // 如果是布尔类型
      startClusteringKeyValue = clusteringKeyValues.get(0); // 使用第一个值作为起始值
      endClusteringKeyValue = clusteringKeyValues.get(1); // 使用第二个值作为结束值
    } else { // 其他数据类型
      startClusteringKeyValue = clusteringKeyValues.get(4); // 使用第五个值作为起始值
      endClusteringKeyValue = clusteringKeyValues.get(14); // 使用第十五个值作为结束值
    }

    List<Column<?>> expected = // 创建期望结果列表
        getExpected( // 根据参数计算期望结果
            clusteringKeyValues, // 聚类键值列表
            startClusteringKeyValue, // 起始聚类键值
            startInclusive, // 起始值是否包含
            endClusteringKeyValue, // 结束聚类键值
            endInclusive, // 结束值是否包含
            orderingType); // 排序类型

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startClusteringKeyValue, // 起始聚类键值
            startInclusive, // 起始值是否包含
            endClusteringKeyValue, // 结束聚类键值
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startInclusive, // 起始值是否包含
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            withLimit)); // 是否使用限制
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyRangeWithSameValues_ShouldReturnProperResult() // 测试聚类键范围起始和结束值相同时扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean startInclusive : Arrays.asList(true, false)) { // 遍历起始值是否包含
          for (boolean endInclusive : Arrays.asList(true, false)) { // 遍历结束值是否包含
            for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
              for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
                scan_WithClusteringKeyRangeWithSameValues_ShouldReturnProperResult( // 调用实际测试方法
                    clusteringKeyValues, // 聚类键值列表
                    clusteringKeyType, // 聚类键数据类型
                    clusteringOrder, // 排序顺序
                    startInclusive, // 起始值是否包含
                    endInclusive, // 结束值是否包含
                    orderingType, // 排序类型
                    withLimit); // 是否使用限制
              }
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyRangeWithSameValues_ShouldReturnProperResult( // 聚类键范围起始和结束值相同的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean startInclusive, // 起始值是否包含
      boolean endInclusive, // 结束值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> startAndEndClusteringKeyValue; // 起始和结束相同的聚类键值
    if (clusteringKeyType == DataType.BOOLEAN) { // 如果是布尔类型
      startAndEndClusteringKeyValue = clusteringKeyValues.get(0); // 使用第一个值
    } else { // 其他数据类型
      startAndEndClusteringKeyValue = clusteringKeyValues.get(9); // 使用第十个值
    }

    List<Column<?>> expected = // 创建期望结果列表
        getExpected( // 根据参数计算期望结果
            clusteringKeyValues, // 聚类键值列表
            startAndEndClusteringKeyValue, // 起始和结束聚类键值
            startInclusive, // 起始值是否包含
            startAndEndClusteringKeyValue, // 起始和结束聚类键值（相同）
            endInclusive, // 结束值是否包含
            orderingType); // 排序类型

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startAndEndClusteringKeyValue, // 起始和结束聚类键值
            startInclusive, // 起始值是否包含
            startAndEndClusteringKeyValue, // 起始和结束聚类键值（相同）
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startInclusive, // 起始值是否包含
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            withLimit)); // 是否使用限制
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyRangeWithMinAndMaxValue_ShouldReturnProperResult() // 测试聚类键范围使用最小和最大值时扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean startInclusive : Arrays.asList(true, false)) { // 遍历起始值是否包含
          for (boolean endInclusive : Arrays.asList(true, false)) { // 遍历结束值是否包含
            for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
              for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
                scan_WithClusteringKeyRangeWithMinAndMaxValue_ShouldReturnProperResult( // 调用实际测试方法
                    clusteringKeyValues, // 聚类键值列表
                    clusteringKeyType, // 聚类键数据类型
                    clusteringOrder, // 排序顺序
                    startInclusive, // 起始值是否包含
                    endInclusive, // 结束值是否包含
                    orderingType, // 排序类型
                    withLimit); // 是否使用限制
              }
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyRangeWithMinAndMaxValue_ShouldReturnProperResult( // 聚类键范围使用最小和最大值的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean startInclusive, // 起始值是否包含
      boolean endInclusive, // 结束值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> startClusteringKeyValue = getColumnWithMinValue(CLUSTERING_KEY, clusteringKeyType); // 获取该数据类型的最小值作为起始值
    Column<?> endClusteringKeyValue = getColumnWithMaxValue(CLUSTERING_KEY, clusteringKeyType); // 获取该数据类型的最大值作为结束值
    List<Column<?>> expected = // 创建期望结果列表
        getExpected( // 根据参数计算期望结果
            clusteringKeyValues, // 聚类键值列表
            startClusteringKeyValue, // 起始聚类键值（最小值）
            startInclusive, // 起始值是否包含
            endClusteringKeyValue, // 结束聚类键值（最大值）
            endInclusive, // 结束值是否包含
            orderingType); // 排序类型

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startClusteringKeyValue, // 起始聚类键值（最小值）
            startInclusive, // 起始值是否包含
            endClusteringKeyValue, // 结束聚类键值（最大值）
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startInclusive, // 起始值是否包含
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            withLimit)); // 是否使用限制
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyStartRange_ShouldReturnProperResult() // 测试在指定聚类键起始范围下扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean startInclusive : Arrays.asList(true, false)) { // 遍历起始值是否包含
          for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
            for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
              scan_WithClusteringKeyStartRange_ShouldReturnProperResult( // 调用实际测试方法
                  clusteringKeyValues, // 聚类键值列表
                  clusteringKeyType, // 聚类键数据类型
                  clusteringOrder, // 排序顺序
                  startInclusive, // 起始值是否包含
                  orderingType, // 排序类型
                  withLimit); // 是否使用限制
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyStartRange_ShouldReturnProperResult( // 带聚类键起始范围扫描的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean startInclusive, // 起始值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> startClusteringKeyValue; // 起始聚类键值
    if (clusteringKeyType == DataType.BOOLEAN) { // 如果是布尔类型
      startClusteringKeyValue = clusteringKeyValues.get(0); // 使用第一个值作为起始值
    } else { // 其他数据类型
      startClusteringKeyValue = clusteringKeyValues.get(4); // 使用第五个值作为起始值
    }

    List<Column<?>> expected = // 创建期望结果列表
        getExpected( // 根据参数计算期望结果
            clusteringKeyValues, startClusteringKeyValue, startInclusive, null, null, orderingType); // 只指定起始范围

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startClusteringKeyValue, // 起始聚类键值
            startInclusive, // 起始值是否包含
            null, // 结束聚类键值为null（不限制结束范围）
            null, // 结束值是否包含为null
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, clusteringOrder, startInclusive, null, orderingType, withLimit)); // 只描述起始范围相关信息
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyStartRangeWithMinValue_ShouldReturnProperResult() // 测试聚类键起始范围使用最小值时扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean startInclusive : Arrays.asList(true, false)) { // 遍历起始值是否包含
          for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
            for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
              scan_WithClusteringKeyStartRangeWithMinValue_ShouldReturnProperResult( // 调用实际测试方法
                  clusteringKeyValues, // 聚类键值列表
                  clusteringKeyType, // 聚类键数据类型
                  clusteringOrder, // 排序顺序
                  startInclusive, // 起始值是否包含
                  orderingType, // 排序类型
                  withLimit); // 是否使用限制
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyStartRangeWithMinValue_ShouldReturnProperResult( // 聚类键起始范围使用最小值的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean startInclusive, // 起始值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> startClusteringKeyValue = getColumnWithMinValue(CLUSTERING_KEY, clusteringKeyType); // 获取该数据类型的最小值作为起始值
    List<Column<?>> expected = // 创建期望结果列表
        getExpected( // 根据参数计算期望结果
            clusteringKeyValues, startClusteringKeyValue, startInclusive, null, null, orderingType); // 只指定起始范围（最小值）

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            startClusteringKeyValue, // 起始聚类键值（最小值）
            startInclusive, // 起始值是否包含
            null, // 结束聚类键值为null（不限制结束范围）
            null, // 结束值是否包含为null
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, clusteringOrder, startInclusive, null, orderingType, withLimit)); // 只描述起始范围相关信息
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyEndRange_ShouldReturnProperResult() // 测试在指定聚类键结束范围下扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean endInclusive : Arrays.asList(true, false)) { // 遍历结束值是否包含
          for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
            for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
              scan_WithClusteringKeyEndRange_ShouldReturnProperResult( // 调用实际测试方法
                  clusteringKeyValues, // 聚类键值列表
                  clusteringKeyType, // 聚类键数据类型
                  clusteringOrder, // 排序顺序
                  endInclusive, // 结束值是否包含
                  orderingType, // 排序类型
                  withLimit); // 是否使用限制
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyEndRange_ShouldReturnProperResult( // 带聚类键结束范围扫描的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean endInclusive, // 结束值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> endClusteringKeyValue; // 结束聚类键值
    if (clusteringKeyType == DataType.BOOLEAN) { // 如果是布尔类型
      endClusteringKeyValue = clusteringKeyValues.get(1); // 使用第二个值作为结束值
    } else { // 其他数据类型
      endClusteringKeyValue = clusteringKeyValues.get(14); // 使用第十五个值作为结束值
    }

    List<Column<?>> expected = // 创建期望结果列表
        getExpected( // 根据参数计算期望结果
            clusteringKeyValues, null, null, endClusteringKeyValue, endInclusive, orderingType); // 只指定结束范围

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            null, // 起始聚类键值为null（不限制起始范围）
            null, // 起始值是否包含为null
            endClusteringKeyValue, // 结束聚类键值
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, clusteringOrder, null, endInclusive, orderingType, withLimit)); // 只描述结束范围相关信息
  }

  @Test // 标记为测试方法
  public void scan_WithClusteringKeyEndRangeWithMaxValue_ShouldReturnProperResult() // 测试聚类键结束范围使用最大值时扫描应返回正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    for (DataType clusteringKeyType : clusteringKeyTypes) { // 遍历所有聚类键数据类型
      for (Order clusteringOrder : Order.values()) { // 遍历所有排序顺序
        random.setSeed(seed); // 重置随机种子

        truncateTable(clusteringKeyType, clusteringOrder); // 清空表数据
        List<Column<?>> clusteringKeyValues = prepareRecords(clusteringKeyType, clusteringOrder); // 准备测试数据
        for (boolean endInclusive : Arrays.asList(true, false)) { // 遍历结束值是否包含
          for (OrderingType orderingType : OrderingType.values()) { // 遍历所有排序类型
            for (boolean withLimit : Arrays.asList(false, true)) { // 遍历是否使用限制
              scan_WithClusteringKeyEndRangeWithMaxValue_ShouldReturnProperResult( // 调用实际测试方法
                  clusteringKeyValues, // 聚类键值列表
                  clusteringKeyType, // 聚类键数据类型
                  clusteringOrder, // 排序顺序
                  endInclusive, // 结束值是否包含
                  orderingType, // 排序类型
                  withLimit); // 是否使用限制
            }
          }
        }
      }
    }
  }

  private void scan_WithClusteringKeyEndRangeWithMaxValue_ShouldReturnProperResult( // 聚类键结束范围使用最大值的实际测试方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      boolean endInclusive, // 结束值是否包含
      OrderingType orderingType, // 排序类型
      boolean withLimit) // 是否使用限制
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备阶段
    Column<?> endClusteringKey = getColumnWithMaxValue(CLUSTERING_KEY, clusteringKeyType); // 获取该数据类型的最大值作为结束值
    List<Column<?>> expected = // 创建期望结果列表
        getExpected(clusteringKeyValues, null, null, endClusteringKey, endInclusive, orderingType); // 只指定结束范围（最大值）

    int limit = getLimit(withLimit, expected); // 获取限制值
    if (limit > 0) { // 如果设置了限制
      expected = expected.subList(0, limit); // 截取期望结果到限制数量
    }

    Scan scan = // 创建扫描对象
        getScan( // 根据参数构建扫描操作
            clusteringKeyType, // 聚类键数据类型
            clusteringOrder, // 排序顺序
            null, // 起始聚类键值为null（不限制起始范围）
            null, // 起始值是否包含为null
            endClusteringKey, // 结束聚类键值（最大值）
            endInclusive, // 结束值是否包含
            orderingType, // 排序类型
            limit); // 限制值

    // Act // 执行阶段
    List<Result> actual = scanAll(scan); // 执行扫描并获取实际结果

    // Assert // 断言阶段
    assertScanResult( // 断言扫描结果
        actual, // 实际结果
        expected, // 期望结果
        description( // 提供描述信息
            clusteringKeyType, clusteringOrder, null, endInclusive, orderingType, withLimit)); // 只描述结束范围相关信息
  }

  private List<Column<?>> prepareRecords(DataType clusteringKeyType, Order clusteringOrder) // 准备测试记录的方法
      throws ExecutionException { // 可能抛出执行异常
    List<Column<?>> ret = new ArrayList<>(); // 创建返回列表，用于存储聚类键值
    List<Put> puts = new ArrayList<>(); // 创建Put操作列表，用于批量插入数据

    if (clusteringKeyType == DataType.BOOLEAN) { // 如果是布尔类型
      TestUtils.booleanColumns(CLUSTERING_KEY) // 获取所有布尔类型的列值
          .forEach( // 遍历每个布尔值
              clusteringKeyValue -> { // 处理每个布尔值
                ret.add(clusteringKeyValue); // 将聚类键值添加到返回列表
                puts.add(preparePut(clusteringKeyType, clusteringOrder, clusteringKeyValue)); // 准备Put操作
              });
    } else { // 其他数据类型
      Set<Column<?>> valueSet = new HashSet<>(); // 创建集合用于去重

      // Add min and max clustering key values // 添加最小和最大聚类键值
      Arrays.asList( // 创建包含最小和最大值的列表
              getColumnWithMinValue(CLUSTERING_KEY, clusteringKeyType), // 获取最小值
              getColumnWithMaxValue(CLUSTERING_KEY, clusteringKeyType)) // 获取最大值
          .forEach( // 遍历这两个值
              clusteringKeyValue -> { // 处理每个值
                valueSet.add(clusteringKeyValue); // 添加到去重集合
                ret.add(clusteringKeyValue); // 添加到返回列表
                puts.add(preparePut(clusteringKeyType, clusteringOrder, clusteringKeyValue)); // 准备Put操作
              });

      IntStream.range(0, CLUSTERING_KEY_NUM - 2) // 生成剩余数量的随机值（总数减去最小和最大值）
          .forEach( // 遍历每个索引
              i -> { // 处理每个索引
                Column<?> clusteringKeyValue; // 声明聚类键值变量
                while (true) { // 无限循环，直到生成不重复的值
                  clusteringKeyValue = // 生成随机聚类键值
                      getColumnWithRandomValue(random, CLUSTERING_KEY, clusteringKeyType); // 使用随机数生成器生成随机值
                  // reject duplication // 拒绝重复值
                  if (!valueSet.contains(clusteringKeyValue)) { // 如果值不重复
                    valueSet.add(clusteringKeyValue); // 添加到去重集合
                    break; // 跳出循环
                  }
                }

                ret.add(clusteringKeyValue); // 添加到返回列表
                puts.add(preparePut(clusteringKeyType, clusteringOrder, clusteringKeyValue)); // 准备Put操作
              });
    }
    try { // 尝试批量插入数据
      List<Put> buffer = new ArrayList<>(); // 创建缓冲区列表
      for (Put put : puts) { // 遍历所有Put操作
        buffer.add(put); // 添加到缓冲区
        if (buffer.size() == 20) { // 如果缓冲区达到20条
          storage.mutate(buffer); // 执行批量插入
          buffer.clear(); // 清空缓冲区
        }
      }
      if (!buffer.isEmpty()) { // 如果缓冲区还有剩余数据
        storage.mutate(buffer); // 执行剩余数据的批量插入
      }
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException("Put data to database failed", e); // 抛出新的执行异常
    }

    ret.sort( // 对返回列表进行排序
        clusteringOrder == Order.ASC // 根据排序顺序选择比较器
            ? com.google.common.collect.Ordering.natural() // 升序使用自然顺序
            : com.google.common.collect.Ordering.natural().reverse()); // 降序使用反转的自然顺序
    return ret; // 返回排序后的聚类键值列表
  }

  private Put preparePut( // 准备Put操作的方法
      DataType clusteringKeyType, Order clusteringOrder, Column<?> clusteringKeyValue) { // 参数：聚类键数据类型、排序顺序、聚类键值
    return Put.newBuilder() // 开始构建Put操作
        .namespace(namespace) // 设置命名空间
        .table(getTableName(clusteringKeyType, clusteringOrder)) // 设置表名
        .partitionKey(getPartitionKey()) // 设置分区键
        .clusteringKey(Key.newBuilder().add(clusteringKeyValue).build()) // 设置聚类键
        .intValue(COL_NAME, 1) // 设置普通列的值为1
        .build(); // 完成Put操作构建
  }

  private Key getPartitionKey() { // 获取分区键的方法
    return Key.ofInt(PARTITION_KEY, 1); // 返回值为1的分区键
  }

  protected Column<?> getColumnWithRandomValue( // 获取随机值列的方法
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType); // 调用TestUtils工具方法生成随机值列
  }

  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取最小值列的方法
    return TestUtils.getColumnWithMinValue(columnName, dataType); // 调用TestUtils工具方法生成最小值列
  }

  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取最大值列的方法
    return TestUtils.getColumnWithMaxValue(columnName, dataType); // 调用TestUtils工具方法生成最大值列
  }

  private String description( // 生成测试描述信息的方法
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      @Nullable Boolean startInclusive, // 起始值是否包含（可为null）
      @Nullable Boolean endInclusive, // 结束值是否包含（可为null）
      OrderingType orderingType, // 排序类型
      boolean withLimit) { // 是否使用限制
    StringBuilder builder = new StringBuilder(); // 创建字符串构建器
    builder.append( // 添加基本信息
        String.format( // 格式化字符串
            "failed with clusteringKeyType: %s, clusteringOrder: %s", // 格式：数据类型和排序顺序
            clusteringKeyType, clusteringOrder)); // 填充参数
    if (startInclusive != null) { // 如果指定了起始包含标志
      builder.append(String.format(", startInclusive: %s", startInclusive)); // 添加起始包含信息
    }
    if (endInclusive != null) { // 如果指定了结束包含标志
      builder.append(String.format(", endInclusive: %s", endInclusive)); // 添加结束包含信息
    }
    builder.append(String.format(", orderingType: %s, withLimit: %b", orderingType, withLimit)); // 添加排序类型和限制信息
    return builder.toString(); // 返回构建的描述字符串
  }

  private List<Result> scanAll(Scan scan) throws ExecutionException, IOException { // 执行扫描并返回所有结果的方法
    try (Scanner scanner = storage.scan(scan)) { // 创建扫描器并使用try-with-resources确保资源释放
      return scanner.all(); // 返回所有扫描结果
    }
  }

  private List<Column<?>> getExpected( // 计算期望结果的方法
      List<Column<?>> clusteringKeyValues, // 聚类键值列表
      @Nullable Column<?> startClusteringKeyValue, // 起始聚类键值（可为null）
      @Nullable Boolean startInclusive, // 起始值是否包含（可为null）
      @Nullable Column<?> endClusteringKeyValue, // 结束聚类键值（可为null）
      @Nullable Boolean endInclusive, // 结束值是否包含（可为null）
      OrderingType orderingType) { // 排序类型
    List<Column<?>> ret = new ArrayList<>(); // 创建返回列表
    for (Column<?> clusteringKeyValue : clusteringKeyValues) { // 遍历所有聚类键值
      if (startClusteringKeyValue != null && startInclusive != null) { // 如果指定了起始值和包含标志
        int compare = // 比较当前值与起始值
            Objects.compare( // 使用Objects工具类比较
                clusteringKeyValue, // 当前聚类键值
                startClusteringKeyValue, // 起始聚类键值
                com.google.common.collect.Ordering.natural()); // 使用自然顺序比较器
        if (!(startInclusive ? compare >= 0 : compare > 0)) { // 根据包含标志判断是否满足起始条件
          continue; // 不满足则跳过
        }
      }
      if (endClusteringKeyValue != null && endInclusive != null) { // 如果指定了结束值和包含标志
        int compare = // 比较当前值与结束值
            Objects.compare( // 使用Objects工具类比较
                clusteringKeyValue, // 当前聚类键值
                endClusteringKeyValue, // 结束聚类键值
                com.google.common.collect.Ordering.natural()); // 使用自然顺序比较器
        if (!(endInclusive ? compare <= 0 : compare < 0)) { // 根据包含标志判断是否满足结束条件
          continue; // 不满足则跳过
        }
      }
      ret.add(clusteringKeyValue); // 添加满足条件的值到返回列表
    }
    if (orderingType == OrderingType.REVERSED) { // 如果排序类型为反转
      Collections.reverse(ret); // 反转返回列表
    }
    return ret; // 返回期望结果列表
  }

  private int getLimit(boolean withLimit, List<Column<?>> expected) { // 获取限制值的方法
    int limit = 0; // 初始化限制值为0
    if (withLimit && !expected.isEmpty()) { // 如果需要限制且期望结果不为空
      if (expected.size() == 1) { // 如果期望结果只有一条
        limit = 1; // 限制值设为1
      } else { // 如果期望结果有多条
        limit = random.nextInt(expected.size() - 1) + 1; // 随机生成1到期望结果数量之间的限制值
      }
    }
    return limit; // 返回限制值
  }

  private Scan getScan( // 构建扫描对象的方法
      DataType clusteringKeyType, // 聚类键数据类型
      Order clusteringOrder, // 排序顺序
      @Nullable Column<?> startClusteringKeyValue, // 起始聚类键值（可为null）
      @Nullable Boolean startInclusive, // 起始值是否包含（可为null）
      @Nullable Column<?> endClusteringKeyValue, // 结束聚类键值（可为null）
      @Nullable Boolean endInclusive, // 结束值是否包含（可为null）
      OrderingType orderingType, // 排序类型
      int limit) { // 限制值
    ScanBuilder.BuildableScanWithPartitionKey scan = // 开始构建扫描对象
        Scan.newBuilder() // 创建Scan构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName(clusteringKeyType, clusteringOrder)) // 设置表名
            .partitionKey(getPartitionKey()); // 设置分区键
    if (startClusteringKeyValue != null && startInclusive != null) { // 如果指定了起始值和包含标志
      scan.start(Key.newBuilder().add(startClusteringKeyValue).build(), startInclusive); // 设置扫描起始范围
    }
    if (endClusteringKeyValue != null && endInclusive != null) { // 如果指定了结束值和包含标志
      scan.end(Key.newBuilder().add(endClusteringKeyValue).build(), endInclusive); // 设置扫描结束范围
    }
    switch (orderingType) { // 根据排序类型设置排序
      case SPECIFIED: // 指定排序
        scan.ordering(TestUtils.getOrdering(CLUSTERING_KEY, clusteringOrder)); // 使用默认排序顺序
        break; // 跳出switch
      case REVERSED: // 反转排序
        scan.ordering( // 设置反转排序
            TestUtils.getOrdering(CLUSTERING_KEY, TestUtils.reverseOrder(clusteringOrder))); // 使用相反的排序顺序
        break; // 跳出switch
      case NOTHING: // 不指定排序
        break; // 跳出switch，使用默认排序
      default: // 默认情况
        throw new AssertionError(); // 抛出断言错误，表示不应该到达这里
    }
    if (limit > 0) { // 如果设置了限制值
      scan.limit(limit); // 设置扫描结果数量限制
    }
    return scan.build(); // 完成扫描对象构建并返回
  }

  private void assertScanResult( // 断言扫描结果的方法
      List<Result> actualResults, // 实际扫描结果列表
      List<Column<?>> expected, // 期望的聚类键值列表
      String description) { // 描述信息，用于失败时的错误提示
    List<Column<?>> actual = new ArrayList<>(); // 创建实际结果列表
    for (Result actualResult : actualResults) { // 遍历每个实际结果
      assertThat(actualResult.contains(CLUSTERING_KEY)).isTrue(); // 断言结果包含聚类键列
      actual.add(actualResult.getColumns().get(CLUSTERING_KEY)); // 提取聚类键值并添加到实际结果列表
    }
    assertThat(actual).describedAs(description).isEqualTo(expected); // 断言实际结果等于期望结果，并附带描述信息
  }
} // 类结束