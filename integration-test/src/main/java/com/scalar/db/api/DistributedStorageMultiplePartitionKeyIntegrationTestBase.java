package com.scalar.db.api; // 定义包名，声明该类属于com.scalar.db.api包

import com.google.common.collect.ArrayListMultimap; // 导入Google Guava库的ArrayListMultimap类，用于创建基于ArrayList的多值映射
import com.google.common.collect.ListMultimap; // 导入Google Guava库的ListMultimap接口，定义多值映射的行为
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常类，用于处理存储操作中的执行错误
import com.scalar.db.io.Column; // 导入ScalarDB的Column类，表示数据库表中的列
import com.scalar.db.io.DataType; // 导入ScalarDB的DataType枚举，定义支持的数据类型（如INT、TEXT、BLOB等）
import com.scalar.db.io.Key; // 导入ScalarDB的Key类，表示数据库表的键（包括分区键和聚簇键）
import com.scalar.db.service.StorageFactory; // 导入ScalarDB的StorageFactory类，用于创建Storage和StorageAdmin实例的工厂类
import com.scalar.db.util.TestUtils; // 导入ScalarDB的TestUtils工具类，提供测试辅助方法（如生成随机值、最小值、最大值等）
import java.util.ArrayList; // 导入Java标准库的ArrayList类，提供动态数组实现
import java.util.Arrays; // 导入Java标准库的Arrays类，提供数组操作工具方法
import java.util.Collections; // 导入Java标准库的Collections类，提供集合操作工具方法（如创建不可修改的空集合）
import java.util.HashSet; // 导入Java标准库的HashSet类，提供基于哈希表的Set实现，用于去重
import java.util.List; // 导入Java标准库的List接口，定义有序集合的行为
import java.util.Map; // 导入Java标准库的Map接口，定义键值对映射的行为
import java.util.Optional; // 导入Java标准库的Optional类，用于包装可能为null的值，避免空指针异常
import java.util.Properties; // 导入Java标准库的Properties类，用于管理配置属性（键值对形式）
import java.util.Random; // 导入Java标准库的Random类，用于生成伪随机数
import java.util.Set; // 导入Java标准库的Set接口，定义不重复集合的行为
import java.util.concurrent.Callable; // 导入Java并发库的Callable接口，定义可以返回结果并抛出异常的任务
import java.util.concurrent.ExecutorService; // 导入Java并发库的ExecutorService接口，定义线程池的行为，用于管理异步任务执行
import java.util.concurrent.Executors; // 导入Java并发库的Executors类，提供创建线程池的工厂方法
import java.util.concurrent.Future; // 导入Java并发库的Future接口，表示异步计算的结果
import java.util.stream.IntStream; // 导入Java流式API的IntStream类，用于处理int类型的元素流
import org.assertj.core.api.Assertions; // 导入AssertJ断言库的Assertions类，提供流式断言方法用于测试验证
import org.junit.jupiter.api.AfterAll; // 导入JUnit 5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit 5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit 5的TestInstance注解，配置测试实例的生命周期
import org.slf4j.Logger; // 导入SLF4J日志框架的Logger接口，定义日志记录的行为
import org.slf4j.LoggerFactory; // 导入SLF4J日志框架的LoggerFactory类，用于创建Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即所有测试方法共享同一个测试实例
public abstract class DistributedStorageMultiplePartitionKeyIntegrationTestBase { // 定义抽象基类，用于测试分布式存储的多分区键功能，所有具体存储实现（Cassandra、DynamoDB、JDBC等）继承此类进行集成测试
  private static final Logger logger = // 声明静态常量logger，用于记录日志信息
      LoggerFactory.getLogger(DistributedStorageMultiplePartitionKeyIntegrationTestBase.class); // 通过LoggerFactory获取当前类的Logger实例

  private static final String TEST_NAME = "storage_mul_pkey"; // 定义测试名称常量，用于标识该测试为多分区键存储测试
  private static final String NAMESPACE_BASE_NAME = "int_test_" + TEST_NAME + "_"; // 定义命名空间基础名称常量，用于生成测试命名空间
  private static final String FIRST_PARTITION_KEY = "pkey1"; // 定义第一个分区键的列名常量
  private static final String SECOND_PARTITION_KEY = "pkey2"; // 定义第二个分区键的列名常量
  private static final String COL_NAME = "col"; // 定义普通列的列名常量

  private static final int FIRST_PARTITION_KEY_NUM = 5; // 定义第一个分区键的测试值数量常量，用于生成测试数据
  private static final int SECOND_PARTITION_KEY_NUM = 5; // 定义第二个分区键的测试值数量常量，用于生成测试数据

  private static final Random random = new Random(); // 声明静态常量random，用于生成随机数，确保测试数据的随机性

  private static final int THREAD_NUM = 10; // 定义并发线程数常量，用于并行执行DDL操作

  private DistributedStorageAdmin admin; // 声明DistributedStorageAdmin实例变量，用于执行管理操作（创建/删除表和命名空间）
  private DistributedStorage storage; // 声明DistributedStorage实例变量，用于执行数据操作（get、put、delete等）
  private String namespaceBaseName; // 声明命名空间基础名称变量，存储实际的命名空间基础名称

  // Key: firstPartitionKeyType, Value: secondPartitionKeyType
  private ListMultimap<DataType, DataType> partitionKeyTypes; // 声明多值映射变量，键为第一个分区键的数据类型，值为第二个分区键的数据类型列表，用于遍历所有数据类型组合

  private long seed; // 声明随机数种子变量，用于记录测试中使用的随机种子，便于问题复现

  private ExecutorService executorService; // 声明线程池变量，用于并行执行DDL操作

  @BeforeAll // 标注该方法在所有测试方法执行前运行一次
  public void beforeAll() throws Exception { // 定义测试前初始化方法，抛出异常以处理可能的初始化错误
    initialize(TEST_NAME); // 调用initialize方法进行子类特定的初始化（可被子类重写）
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 通过StorageFactory创建工厂实例，传入测试配置属性
    admin = factory.getStorageAdmin(); // 从工厂获取DistributedStorageAdmin实例，用于管理操作
    namespaceBaseName = getNamespaceBaseName(); // 获取命名空间基础名称
    partitionKeyTypes = getPartitionKeyTypes(); // 获取分区键类型组合映射
    executorService = Executors.newFixedThreadPool(getThreadNum()); // 创建固定大小的线程池，用于并行执行DDL
    createTables(); // 创建测试所需的表和命名空间
    storage = factory.getStorage(); // 从工厂获取DistributedStorage实例，用于数据操作
    seed = System.currentTimeMillis(); // 记录当前时间戳作为随机种子
    System.out.println("The seed used in the multiple partition key integration test is " + seed); // 输出随机种子信息，便于问题复现
  }

  protected void initialize(String testName) throws Exception {} // 定义初始化方法，子类可重写此方法进行特定初始化，默认为空实现

  protected abstract Properties getProperties(String testName); // 定义抽象方法，要求子类提供测试配置属性，用于创建StorageFactory

  protected String getNamespaceBaseName() { // 定义获取命名空间基础名称的方法
    return NAMESPACE_BASE_NAME; // 返回默认的命名空间基础名称常量
  }

  protected ListMultimap<DataType, DataType> getPartitionKeyTypes() { // 定义获取分区键类型组合的方法
    ListMultimap<DataType, DataType> partitionKeyTypes = ArrayListMultimap.create(); // 创建ArrayListMultimap实例
    for (DataType firstPartitionKeyType : getDataTypes()) { // 遍历所有数据类型作为第一个分区键类型
      for (DataType secondPartitionKeyType : getDataTypes()) { // 遍历所有数据类型作为第二个分区键类型
        partitionKeyTypes.put(firstPartitionKeyType, secondPartitionKeyType); // 将类型组合添加到映射中
      }
    }
    return partitionKeyTypes; // 返回包含所有类型组合的映射
  }

  protected int getThreadNum() { // 定义获取线程数的方法
    return THREAD_NUM; // 返回默认的线程数常量
  }

  protected boolean isParallelDdlSupported() { // 定义是否支持并行DDL的方法
    return true; // 默认返回true，表示支持并行执行DDL操作
  }

  private void createTables() throws java.util.concurrent.ExecutionException, InterruptedException { // 定义创建表的方法，抛出并发执行异常
    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建Callable列表，用于存储DDL任务

    Map<String, String> options = getCreationOptions(); // 获取表创建选项（如复制因子、一致性级别等）
    for (DataType firstPartitionKeyType : partitionKeyTypes.keySet()) { // 遍历第一个分区键类型集合
      Callable<Void> testCallable = // 创建Callable任务，用于创建命名空间和表
          () -> { // 使用Lambda表达式定义任务逻辑
            admin.createNamespace(getNamespaceName(firstPartitionKeyType), true, options); // 创建命名空间，true表示如果已存在则忽略
            for (DataType secondPartitionKeyType : partitionKeyTypes.get(firstPartitionKeyType)) { // 遍历对应的第二个分区键类型列表
              createTable(firstPartitionKeyType, secondPartitionKeyType, options); // 调用createTable方法创建表
            }
            return null; // 返回null表示任务完成
          };
      testCallables.add(testCallable); // 将任务添加到Callable列表
    }

    // We firstly execute the first one and then the rest. This is because the first table creation
    // creates the metadata table, and this process can't be handled in multiple threads/processes
    // at the same time.
    executeDdls(testCallables.subList(0, 1)); // 首先执行第一个任务，因为第一个表创建会初始化元数据表，不能并发执行
    executeDdls(testCallables.subList(1, testCallables.size())); // 然后并行执行剩余的任务
  }

  protected Map<String, String> getCreationOptions() { // 定义获取创建选项的方法
    return Collections.emptyMap(); // 返回空的不可修改Map，表示不使用特殊创建选项
  }

  private void createTable( // 定义创建表的方法
      DataType firstPartitionKeyType, DataType secondPartitionKeyType, Map<String, String> options) // 参数：第一个分区键类型、第二个分区键类型、创建选项
      throws ExecutionException { // 抛出执行异常
    admin.createTable( // 调用admin的createTable方法创建表
        getNamespaceName(firstPartitionKeyType), // 获取命名空间名称
        getTableName(firstPartitionKeyType, secondPartitionKeyType), // 获取表名
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addColumn(FIRST_PARTITION_KEY, firstPartitionKeyType) // 添加第一个分区键列
            .addColumn(SECOND_PARTITION_KEY, secondPartitionKeyType) // 添加第二个分区键列
            .addColumn(COL_NAME, DataType.INT) // 添加普通列，数据类型为INT
            .addPartitionKey(FIRST_PARTITION_KEY) // 将第一个列设置为分区键
            .addPartitionKey(SECOND_PARTITION_KEY) // 将第二个列设置为分区键（复合分区键）
            .build(), // 构建表元数据对象
        true, // true表示如果表已存在则忽略
        options); // 传入创建选项
  }

  @AfterAll // 标注该方法在所有测试方法执行后运行一次
  public void afterAll() throws Exception { // 定义测试后清理方法，抛出异常以处理可能的清理错误
    try { // 捕获异常
      dropTables(); // 调用dropTables方法删除所有测试表和命名空间
    } catch (Exception e) { // 捕获清理过程中的异常
      logger.warn("Failed to drop tables", e); // 记录警告日志
    }

    try { // 捕获异常
      if (admin != null) { // 检查admin是否不为null
        admin.close(); // 关闭admin资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close admin", e); // 记录警告日志
    }

    try { // 捕获异常
      if (storage != null) { // 检查storage是否不为null
        storage.close(); // 关闭storage资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close storage", e); // 记录警告日志
    }
  }

  private void dropTables() throws java.util.concurrent.ExecutionException, InterruptedException { // 定义删除表的方法，抛出并发执行异常
    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建Callable列表，用于存储DDL任务
    for (DataType firstPartitionKeyType : partitionKeyTypes.keySet()) { // 遍历第一个分区键类型集合
      Callable<Void> testCallable = // 创建Callable任务，用于删除表和命名空间
          () -> { // 使用Lambda表达式定义任务逻辑
            for (DataType secondPartitionKeyType : partitionKeyTypes.get(firstPartitionKeyType)) { // 遍历对应的第二个分区键类型列表
              admin.dropTable( // 删除表
                  getNamespaceName(firstPartitionKeyType), // 获取命名空间名称
                  getTableName(firstPartitionKeyType, secondPartitionKeyType)); // 获取表名
            }
            admin.dropNamespace(getNamespaceName(firstPartitionKeyType)); // 删除命名空间
            return null; // 返回null表示任务完成
          };
      testCallables.add(testCallable); // 将任务添加到Callable列表
    }

    // We firstly execute the callables without the last one. And then we execute the last one. This
    // is because the last table deletion deletes the metadata table, and this process can't be
    // handled in multiple threads/processes at the same time.
    executeDdls(testCallables.subList(0, testCallables.size() - 1)); // 首先并行执行除最后一个之外的所有任务
    executeDdls(testCallables.subList(testCallables.size() - 1, testCallables.size())); // 然后执行最后一个任务，因为最后一个表删除会清理元数据表，不能并发执行
  }

  private void truncateTable(DataType firstPartitionKeyType, DataType secondPartitionKeyType) // 定义清空表的方法
      throws ExecutionException { // 抛出执行异常
    admin.truncateTable( // 调用admin的truncateTable方法清空表
        getNamespaceName(firstPartitionKeyType), // 获取命名空间名称
        getTableName(firstPartitionKeyType, secondPartitionKeyType)); // 获取表名
  }

  private String getTableName(DataType firstPartitionKeyType, DataType secondPartitionKeyType) { // 定义获取表名的方法
    return String.join("_", firstPartitionKeyType.toString(), secondPartitionKeyType.toString()); // 使用下划线连接两个分区键类型名称作为表名
  }

  private String getNamespaceName(DataType firstPartitionKeyType) { // 定义获取命名空间名称的方法
    return namespaceBaseName + firstPartitionKeyType; // 将基础名称与第一个分区键类型拼接作为命名空间名称
  }

  private void executeDdls(List<Callable<Void>> ddls) // 定义执行DDL任务的方法
      throws InterruptedException, java.util.concurrent.ExecutionException { // 抛出并发执行异常
    if (isParallelDdlSupported()) { // 检查是否支持并行DDL
      executeInParallel(ddls); // 支持则并行执行
    } else { // 不支持
      ddls.forEach( // 顺序执行每个任务
          ddl -> { // 遍历每个DDL任务
            try { // 捕获异常
              ddl.call(); // 调用任务
            } catch (Exception e) { // 捕获执行异常
              throw new RuntimeException(e); // 包装为运行时异常抛出
            }
          });
    }
  }

  private void executeInParallel(List<Callable<Void>> testCallables) // 定义并行执行任务的方法
      throws InterruptedException, java.util.concurrent.ExecutionException { // 抛出并发执行异常
    List<Future<Void>> futures = executorService.invokeAll(testCallables); // 使用线程池并行执行所有任务，获取Future列表
    for (Future<Void> future : futures) { // 遍历Future列表
      future.get(); // 等待每个任务完成，如果任务抛出异常则get方法会抛出ExecutionException
    }
  }

  @Test // 标注该方法为测试方法
  public void getAndDelete_ShouldBehaveCorrectly() throws ExecutionException { // 定义测试方法，验证get和delete操作的正确性
    for (DataType firstPartitionKeyType : partitionKeyTypes.keySet()) { // 遍历第一个分区键类型集合
      for (DataType secondPartitionKeyType : partitionKeyTypes.get(firstPartitionKeyType)) { // 遍历对应的第二个分区键类型列表
        random.setSeed(seed); // 重置随机数种子，确保每次测试使用相同的随机序列

        truncateTable(firstPartitionKeyType, secondPartitionKeyType); // 清空表，确保测试环境干净
        List<PartitionKey> partitionKeys = // 准备测试记录，返回分区键列表
            prepareRecords(firstPartitionKeyType, secondPartitionKeyType);

        String description = description(firstPartitionKeyType, secondPartitionKeyType); // 生成测试描述信息，用于断言失败时显示

        // for get
        for (PartitionKey partitionKey : partitionKeys) { // 遍历所有分区键
          // Arrange
          Get get = // 准备Get操作
              prepareGet( // 调用prepareGet方法构建Get对象
                  firstPartitionKeyType, // 第一个分区键类型
                  partitionKey.first, // 第一个分区键值
                  secondPartitionKeyType, // 第二个分区键类型
                  partitionKey.second); // 第二个分区键值

          // Act
          Optional<Result> optResult = storage.get(get); // 执行get操作

          // Assert
          Assertions.assertThat(optResult).describedAs(description).isPresent(); // 断言结果存在
          Result result = optResult.get(); // 获取Result对象
          Assertions.assertThat(result.contains(FIRST_PARTITION_KEY)) // 断言结果包含第一个分区键
              .describedAs(description) // 添加描述信息
              .isTrue(); // 断言为true
          Assertions.assertThat(result.getColumns().get(FIRST_PARTITION_KEY)) // 断言第一个分区键值正确
              .describedAs(description) // 添加描述信息
              .isEqualTo(partitionKey.first); // 断言值等于预期的第一个分区键值
          Assertions.assertThat(result.contains(SECOND_PARTITION_KEY)) // 断言结果包含第二个分区键
              .describedAs(description) // 添加描述信息
              .isTrue(); // 断言为true
          Assertions.assertThat(result.getColumns().get(SECOND_PARTITION_KEY)) // 断言第二个分区键值正确
              .describedAs(description) // 添加描述信息
              .isEqualTo(partitionKey.second); // 断言值等于预期的第二个分区键值
          Assertions.assertThat(result.contains(COL_NAME)).describedAs(description).isTrue(); // 断言结果包含普通列
          Assertions.assertThat(result.getInt(COL_NAME)).describedAs(description).isEqualTo(1); // 断言普通列值为1
        }

        // for delete
        for (PartitionKey partitionKey : partitionKeys) { // 遍历所有分区键
          // Arrange
          Delete delete = // 准备Delete操作
              prepareDelete( // 调用prepareDelete方法构建Delete对象
                  firstPartitionKeyType, // 第一个分区键类型
                  partitionKey.first, // 第一个分区键值
                  secondPartitionKeyType, // 第二个分区键类型
                  partitionKey.second); // 第二个分区键值

          // Act
          storage.delete(delete); // 执行delete操作

          // Assert
          Optional<Result> result = // 再次执行get操作，验证记录已被删除
              storage.get( // 调用storage.get方法
                  prepareGet( // 构建Get对象
                      firstPartitionKeyType, // 第一个分区键类型
                      partitionKey.first, // 第一个分区键值
                      secondPartitionKeyType, // 第二个分区键类型
                      partitionKey.second)); // 第二个分区键值
          Assertions.assertThat(result).describedAs(description).isNotPresent(); // 断言结果不存在，表示删除成功
        }
      }
    }
  }

  private List<PartitionKey> prepareRecords( // 定义准备测试记录的方法
      DataType firstPartitionKeyType, DataType secondPartitionKeyType) throws ExecutionException { // 参数：两个分区键类型，抛出执行异常
    List<Put> puts = new ArrayList<>(); // 创建Put列表，用于存储待插入的数据
    List<PartitionKey> ret = new ArrayList<>(); // 创建分区键列表，用于返回所有生成的分区键

    if (firstPartitionKeyType == DataType.BOOLEAN) { // 如果第一个分区键类型是BOOLEAN
      TestUtils.booleanColumns(FIRST_PARTITION_KEY) // 使用TestUtils生成BOOLEAN类型的列值（true和false）
          .forEach( // 遍历所有BOOLEAN值
              firstPartitionKeyValue -> // 对每个BOOLEAN值
                  prepareRecords( // 递归调用prepareRecords方法
                      firstPartitionKeyType, // 第一个分区键类型
                      firstPartitionKeyValue, // 第一个分区键值
                      secondPartitionKeyType, // 第二个分区键类型
                      puts, // Put列表
                      ret)); // 分区键列表
    } else { // 如果第一个分区键类型不是BOOLEAN
      Set<Column<?>> valueSet = new HashSet<>(); // 创建Set用于去重，确保生成的值不重复

      // Add min and max partition key values
      Arrays.asList( // 创建包含最小值和最大值的列表
              getColumnWithMinValue(FIRST_PARTITION_KEY, firstPartitionKeyType), // 获取第一个分区键的最小值
              getColumnWithMaxValue(FIRST_PARTITION_KEY, firstPartitionKeyType)) // 获取第一个分区键的最大值
          .forEach( // 遍历最小值和最大值
              firstPartitionKeyValue -> { // 对每个值
                valueSet.add(firstPartitionKeyValue); // 添加到Set中用于去重
                prepareRecords( // 递归调用prepareRecords方法
                    firstPartitionKeyType, // 第一个分区键类型
                    firstPartitionKeyValue, // 第一个分区键值
                    secondPartitionKeyType, // 第二个分区键类型
                    puts, // Put列表
                    ret); // 分区键列表
              });

      IntStream.range(0, FIRST_PARTITION_KEY_NUM - 2) // 生成从0到FIRST_PARTITION_KEY_NUM-2的整数流（除去最小值和最大值）
          .forEach( // 遍历每个整数
              i -> { // 对每个索引
                Column<?> firstPartitionKeyValue; // 声明第一个分区键值变量
                while (true) { // 无限循环，直到生成不重复的值
                  firstPartitionKeyValue = // 生成随机值
                      getColumnWithRandomValue(random, FIRST_PARTITION_KEY, firstPartitionKeyType); // 使用TestUtils生成随机值
                  // reject duplication
                  if (!valueSet.contains(firstPartitionKeyValue)) { // 检查值是否已存在
                    valueSet.add(firstPartitionKeyValue); // 添加到Set中
                    break; // 退出循环
                  }
                }
                prepareRecords( // 递归调用prepareRecords方法
                    firstPartitionKeyType, // 第一个分区键类型
                    firstPartitionKeyValue, // 第一个分区键值
                    secondPartitionKeyType, // 第二个分区键类型
                    puts, // Put列表
                    ret); // 分区键列表
              });
    }
    try { // 捕获异常
      for (Put put : puts) { // 遍历所有Put操作
        storage.put(put); // 执行put操作，插入数据到数据库
      }
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException("Put data to database failed", e); // 抛出新的ExecutionException，包装原始异常
    }
    return ret; // 返回所有生成的分区键列表
  }

  private void prepareRecords( // 定义准备记录的递归方法
      DataType firstPartitionKeyType, // 第一个分区键类型
      Column<?> firstPartitionKeyValue, // 第一个分区键值（已确定）
      DataType secondPartitionKeyType, // 第二个分区键类型
      List<Put> puts, // Put列表（用于累积Put操作）
      List<PartitionKey> ret) { // 分区键列表（用于累积分区键）
    if (secondPartitionKeyType == DataType.BOOLEAN) { // 如果第二个分区键类型是BOOLEAN
      TestUtils.booleanColumns(SECOND_PARTITION_KEY) // 使用TestUtils生成BOOLEAN类型的列值（true和false）
          .forEach( // 遍历所有BOOLEAN值
              secondPartitionKeyValue -> { // 对每个BOOLEAN值
                ret.add(new PartitionKey(firstPartitionKeyValue, secondPartitionKeyValue)); // 将分区键添加到返回列表
                puts.add( // 将Put操作添加到Put列表
                    preparePut( // 调用preparePut方法构建Put对象
                        firstPartitionKeyType, // 第一个分区键类型
                        firstPartitionKeyValue, // 第一个分区键值
                        secondPartitionKeyType, // 第二个分区键类型
                        secondPartitionKeyValue)); // 第二个分区键值
              });
    } else { // 如果第二个分区键类型不是BOOLEAN
      Set<Column<?>> valueSet = new HashSet<>(); // 创建Set用于去重，确保生成的值不重复

      // min and max second partition key values
      Arrays.asList( // 创建包含最小值和最大值的列表
              getColumnWithMinValue(SECOND_PARTITION_KEY, secondPartitionKeyType), // 获取第二个分区键的最小值
              getColumnWithMaxValue(SECOND_PARTITION_KEY, secondPartitionKeyType)) // 获取第二个分区键的最大值
          .forEach( // 遍历最小值和最大值
              secondPartitionKeyValue -> { // 对每个值
                ret.add(new PartitionKey(firstPartitionKeyValue, secondPartitionKeyValue)); // 将分区键添加到返回列表
                puts.add( // 将Put操作添加到Put列表
                    preparePut( // 调用preparePut方法构建Put对象
                        firstPartitionKeyType, // 第一个分区键类型
                        firstPartitionKeyValue, // 第一个分区键值
                        secondPartitionKeyType, // 第二个分区键类型
                        secondPartitionKeyValue)); // 第二个分区键值
                valueSet.add(secondPartitionKeyValue); // 添加到Set中用于去重
              });

      for (int i = 0; i < SECOND_PARTITION_KEY_NUM - 2; i++) { // 循环生成SECOND_PARTITION_KEY_NUM-2个随机值（除去最小值和最大值）
        while (true) { // 无限循环，直到生成不重复的值
          Column<?> secondPartitionKeyValue = // 生成随机值
              getColumnWithRandomValue(random, SECOND_PARTITION_KEY, secondPartitionKeyType); // 使用TestUtils生成随机值
          // reject duplication
          if (!valueSet.contains(secondPartitionKeyValue)) { // 检查值是否已存在
            ret.add(new PartitionKey(firstPartitionKeyValue, secondPartitionKeyValue)); // 将分区键添加到返回列表
            puts.add( // 将Put操作添加到Put列表
                preparePut( // 调用preparePut方法构建Put对象
                    firstPartitionKeyType, // 第一个分区键类型
                    firstPartitionKeyValue, // 第一个分区键值
                    secondPartitionKeyType, // 第二个分区键类型
                    secondPartitionKeyValue)); // 第二个分区键值
            valueSet.add(secondPartitionKeyValue); // 添加到Set中用于去重
            break; // 退出循环
          }
        }
      }
    }
  }

  private Put preparePut( // 定义准备Put操作的方法
      DataType firstPartitionKeyType, // 第一个分区键类型
      Column<?> firstPartitionKeyValue, // 第一个分区键值
      DataType secondPartitionKeyType, // 第二个分区键类型
      Column<?> secondPartitionKeyValue) { // 第二个分区键值
    return Put.newBuilder() // 使用Put的构建器创建Put对象
        .namespace(getNamespaceName(firstPartitionKeyType)) // 设置命名空间名称
        .table(getTableName(firstPartitionKeyType, secondPartitionKeyType)) // 设置表名
        .partitionKey( // 设置复合分区键
            Key.newBuilder().add(firstPartitionKeyValue).add(secondPartitionKeyValue).build()) // 使用Key构建器创建包含两个分区键的Key
        .intValue(COL_NAME, 1) // 设置普通列的值为1
        .build(); // 构建Put对象
  }

  private Get prepareGet( // 定义准备Get操作的方法
      DataType firstPartitionKeyType, // 第一个分区键类型
      Column<?> firstPartitionKeyValue, // 第一个分区键值
      DataType secondPartitionKeyType, // 第二个分区键类型
      Column<?> secondPartitionKeyValue) { // 第二个分区键值
    return Get.newBuilder() // 使用Get的构建器创建Get对象
        .namespace(getNamespaceName(firstPartitionKeyType)) // 设置命名空间名称
        .table(getTableName(firstPartitionKeyType, secondPartitionKeyType)) // 设置表名
        .partitionKey( // 设置复合分区键
            Key.newBuilder().add(firstPartitionKeyValue).add(secondPartitionKeyValue).build()) // 使用Key构建器创建包含两个分区键的Key
        .build(); // 构建Get对象
  }

  private Delete prepareDelete( // 定义准备Delete操作的方法
      DataType firstPartitionKeyType, // 第一个分区键类型
      Column<?> firstPartitionKeyValue, // 第一个分区键值
      DataType secondPartitionKeyType, // 第二个分区键类型
      Column<?> secondPartitionKeyValue) { // 第二个分区键值
    return Delete.newBuilder() // 使用Delete的构建器创建Delete对象
        .namespace(getNamespaceName(firstPartitionKeyType)) // 设置命名空间名称
        .table(getTableName(firstPartitionKeyType, secondPartitionKeyType)) // 设置表名
        .partitionKey( // 设置复合分区键
            Key.newBuilder().add(firstPartitionKeyValue).add(secondPartitionKeyValue).build()) // 使用Key构建器创建包含两个分区键的Key
        .build(); // 构建Delete对象
  }

  private String description(DataType firstPartitionKeyType, DataType secondPartitionKeyType) { // 定义生成测试描述的方法
    return String.format( // 使用格式化字符串生成描述
        "failed with firstPartitionKeyType: %s, secondPartitionKeyType: %s", // 格式模板
        firstPartitionKeyType, secondPartitionKeyType); // 填充参数
  }

  protected Column<?> getColumnWithRandomValue( // 定义获取随机值列的方法
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType); // 委托给TestUtils生成随机值列
  }

  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 定义获取最小值列的方法
    return TestUtils.getColumnWithMinValue(columnName, dataType); // 委托给TestUtils生成最小值列
  }

  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 定义获取最大值列的方法
    return TestUtils.getColumnWithMaxValue(columnName, dataType); // 委托给TestUtils生成最大值列
  }

  private static class PartitionKey { // 定义静态内部类PartitionKey，用于表示复合分区键
    public final Column<?> first; // 第一个分区键值，使用final确保不可变
    public final Column<?> second; // 第二个分区键值，使用final确保不可变

    public PartitionKey(Column<?> first, Column<?> second) { // 构造函数，接收两个分区键值
      this.first = first; // 初始化第一个分区键值
      this.second = second; // 初始化第二个分区键值
    }
  }

  protected List<DataType> getDataTypes() { // 定义获取所有数据类型的方法
    return Arrays.asList(DataType.values()); // 返回所有DataType枚举值的列表
  }
}
