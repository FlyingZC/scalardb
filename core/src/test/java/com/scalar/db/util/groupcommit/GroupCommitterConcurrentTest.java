package com.scalar.db.util.groupcommit; // 声明包名，属于groupcommit工具包

import com.google.common.base.MoreObjects; // 导入Google Guava的MoreObjects工具类，用于辅助实现toString方法
import com.google.common.base.Splitter; // 导入Google Guava的Splitter工具类，用于字符串分割
import com.google.common.util.concurrent.MoreExecutors; // 导入Google Guava的MoreExecutors工具类，提供线程池相关的高级功能
import com.google.common.util.concurrent.ThreadFactoryBuilder; // 导入Google Guava的ThreadFactoryBuilder，用于构建线程工厂
import com.google.common.util.concurrent.Uninterruptibles; // 导入Google Guava的Uninterruptibles，提供不可中断的睡眠和等待方法
import java.util.ArrayList; // 导入Java集合框架的ArrayList类，用于动态数组
import java.util.Collections; // 导入Java集合框架的Collections工具类，提供集合操作方法
import java.util.List; // 导入Java集合框架的List接口，表示有序集合
import java.util.Map; // 导入Java集合框架的Map接口，表示键值对映射
import java.util.Random; // 导入Java的Random类，用于生成随机数
import java.util.UUID; // 导入Java的UUID类，用于生成通用唯一标识符
import java.util.concurrent.Callable; // 导入Java并发包的Callable接口，表示可返回结果的任务
import java.util.concurrent.ConcurrentHashMap; // 导入Java并发包的ConcurrentHashMap，线程安全的哈希映射
import java.util.concurrent.ExecutionException; // 导入Java并发包的ExecutionException，表示任务执行异常
import java.util.concurrent.ExecutorService; // 导入Java并发包的ExecutorService接口，表示线程池
import java.util.concurrent.Executors; // 导入Java并发包的Executors工具类，用于创建线程池
import java.util.concurrent.Future; // 导入Java并发包的Future接口，表示异步计算结果
import java.util.concurrent.TimeUnit; // 导入Java并发包的TimeUnit枚举，表示时间单位
import java.util.concurrent.TimeoutException; // 导入Java并发包的TimeoutException，表示超时异常
import java.util.concurrent.atomic.AtomicInteger; // 导入Java并发包的AtomicInteger，原子整数类，用于线程安全的计数
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

class GroupCommitterConcurrentTest { // 测试类，用于对GroupCommitter进行并发测试，验证其在多线程环境下的正确性和性能
  private static class ExpectedException extends RuntimeException { // 自定义异常类，用于标记测试中预期的异常情况
    public ExpectedException(String message) { // 构造函数，接收异常消息
      super(message); // 调用父类RuntimeException的构造函数
    }
  }

  private static class MyKeyManipulator // 自定义键操作器类，实现GroupCommitKeyManipulator接口，用于管理键的生成和转换
      implements GroupCommitKeyManipulator<String, String, String, String, String> { // 实现接口，定义了5个泛型类型参数
    @Override // 重写接口方法
    public String generateParentKey() { // 生成父键的方法，用于标识一个批次
      return UUID.randomUUID().toString(); // 返回随机生成的UUID字符串作为父键
    }

    @Override // 重写接口方法
    public String fullKey(String parentKey, String childKey) { // 生成完整键的方法，将父键和子键组合
      return parentKey + ":" + childKey; // 使用冒号分隔符将父键和子键连接
    }

    @Override // 重写接口方法
    public boolean isFullKey(Object obj) { // 判断对象是否为完整键的方法
      if (!(obj instanceof String)) { // 如果对象不是字符串类型
        return false; // 返回false，表示不是完整键
      }
      String key = (String) obj; // 将对象转换为字符串
      return key.contains(":"); // 检查字符串是否包含冒号分隔符
    }

    @Override // 重写接口方法
    public Keys<String, String, String> keysFromFullKey(String fullKey) { // 从完整键中解析出父键和子键的方法
      List<String> parts = Splitter.on(':').splitToList(fullKey); // 使用冒号分隔符分割完整键
      return new Keys<>(parts.get(0), parts.get(1), fullKey); // 返回包含父键、子键和完整键的Keys对象
    }

    @Override // 重写接口方法
    public String emitFullKeyFromFullKey(String s) { // 从完整键获取发射键的方法
      return s; // 直接返回完整键本身
    }

    @Override // 重写接口方法
    public String emitParentKeyFromParentKey(String s) { // 从父键获取发射键的方法
      return s; // 直接返回父键本身
    }
  }

  private static class Value { // 值类，用于包装测试数据
    public final String v; // 声明最终字符串成员变量，存储实际值

    public Value(String v) { // 构造函数，接收字符串参数
      this.v = v; // 将参数赋值给成员变量
    }

    @Override // 重写Object类的toString方法
    public String toString() { // 返回对象的字符串表示
      return MoreObjects.toStringHelper(this).add("v", v).toString(); // 使用MoreObjects工具生成包含v值的字符串
    }
  }

  private static class KeyAndFuture { // 键和Future的包装类，用于跟踪异步任务
    public final String key; // 声明最终字符串成员变量，存储键

    public KeyAndFuture(String key, Future<Void> future) { // 构造函数，接收键和Future对象
      this.key = key; // 将键参数赋值给成员变量
      this.future = future; // 将Future参数赋值给成员变量
    }

    public final Future<Void> future; // 声明最终Future成员变量，存储异步任务结果
  }

  @Test // 标记为JUnit测试方法
  void testConcurrentlyWithoutWait() // 测试方法：在没有等待的情况下进行并发测试，验证GroupCommitter在高并发无延迟场景下的性能和正确性
      throws ExecutionException, InterruptedException, TimeoutException { // 声明可能抛出的异常类型
    new Runner( // 创建Runner对象来执行测试
            2048, // NumOfThreads，使用2048个线程进行并发测试
            400000, // NumOfRequests，发送40万个请求
            0, // AveragePrepareWaitInMillis，平均准备等待时间为0毫秒
            0, // MultiplexerInMillis，多路复用器延迟为0毫秒
            0, // MaxCommitWaitInMillis，最大提交等待时间为0毫秒
            1, // ErrorBeforeReadyPercentage，准备阶段错误率为1%
            1 // ErrorAfterReadyPercentage，就绪后错误率为1%
            )
        .exec(new GroupCommitConfig(40, 20, 200, 20000, 20, true)); // 执行测试，传入GroupCommitConfig配置对象
  }

  @Test // 标记为JUnit测试方法
  void testConcurrentlyWithWait() // 测试方法：在有等待的情况下进行并发测试，验证GroupCommitter在模拟真实延迟场景下的性能和正确性
      throws ExecutionException, InterruptedException, TimeoutException { // 声明可能抛出的异常类型
    new Runner( // 创建Runner对象来执行测试
            2048, // NumOfThreads，使用2048个线程进行并发测试
            100000, // NumOfRequests，发送10万个请求
            200, // AveragePrepareWaitInMillis，平均准备等待时间为200毫秒
            400, // MultiplexerInMillis，多路复用器延迟为400毫秒
            100, // MaxCommitWaitInMillis，最大提交等待时间为100毫秒
            1, // ErrorBeforeReadyPercentage，准备阶段错误率为1%
            1 // ErrorAfterReadyPercentage，就绪后错误率为1%
            )
        .exec(new GroupCommitConfig(40, 40, 200, 20000, 20, true)); // 执行测试，传入GroupCommitConfig配置对象
  }

  private static class Runner { // 测试运行器类，负责执行并发测试并验证结果
    private final int numOfThreads; // 声明最终整型成员变量，存储线程数量
    private final int numOfRequests; // 声明最终整型成员变量，存储请求数量
    private final int averageDurationBeforeReadyInMillis; // 声明最终整型成员变量，存储就绪前的平均持续时间（毫秒）
    private final int multiplexerInMillis; // 声明最终整型成员变量，存储多路复用器延迟时间（毫秒）
    private final int maxEmitDurationInMillis; // 声明最终整型成员变量，存储最大发射持续时间（毫秒）
    private final int errorBeforeReadyPercentage; // 声明最终整型成员变量，存储就绪前的错误百分比
    private final int errorAfterReadyPercentage; // 声明最终整型成员变量，存储就绪后的错误百分比
    private final Map<String, Boolean> emittedKeys = new ConcurrentHashMap<>(); // 声明并发哈希映射，存储已成功发射的键
    private final Map<String, Boolean> failedKeys = new ConcurrentHashMap<>(); // 声明并发哈希映射，存储失败的键
    private final Random rand = new Random(); // 声明随机数生成器，用于生成随机延迟和错误
    private final AtomicInteger retry = new AtomicInteger(); // 声明原子整数，用于记录重试次数

    Runner( // Runner类的构造函数
        int numOfThreads, // 参数：线程数量
        int numOfRequests, // 参数：请求数量
        int averageDurationBeforeReadyInMillis, // 参数：就绪前的平均持续时间
        int multiplexerInMillis, // 参数：多路复用器延迟时间
        int maxEmitDurationInMillis, // 参数：最大发射持续时间
        int errorBeforeReadyPercentage, // 参数：就绪前的错误百分比
        int errorAfterReadyPercentage) { // 参数：就绪后的错误百分比
      this.numOfThreads = numOfThreads; // 将线程数量参数赋值给成员变量
      this.numOfRequests = numOfRequests; // 将请求数量参数赋值给成员变量
      this.averageDurationBeforeReadyInMillis = averageDurationBeforeReadyInMillis; // 将平均持续时间参数赋值给成员变量
      this.multiplexerInMillis = multiplexerInMillis; // 将多路复用器延迟参数赋值给成员变量
      this.maxEmitDurationInMillis = maxEmitDurationInMillis; // 将最大发射持续时间参数赋值给成员变量
      this.errorBeforeReadyPercentage = errorBeforeReadyPercentage; // 将就绪前错误百分比参数赋值给成员变量
      this.errorAfterReadyPercentage = errorAfterReadyPercentage; // 将就绪后错误百分比参数赋值给成员变量
    }

    // Returns a lambda that will be executed once the group is ready to group-commit.
    private Emittable<String, String, Value> createEmitter() { // 创建发射器的方法，返回一个Emittable接口实例，用于实际执行组提交操作
      return new Emittable<String, String, Value>() { // 创建Emittable接口的匿名实现类
        private void emit(String ignored, List<Value> values) { // 私有发射方法，执行实际的发射逻辑
          if (maxEmitDurationInMillis > 0) { // 如果最大发射持续时间大于0
            int waitInMillis = rand.nextInt(maxEmitDurationInMillis); // 生成随机等待时间
            Uninterruptibles.sleepUninterruptibly(waitInMillis, TimeUnit.MILLISECONDS); // 不可中断地睡眠指定毫秒数
          }
          if (errorAfterReadyPercentage > rand.nextInt(100)) { // 如果随机数小于错误百分比，模拟发射失败
            for (Value v : values) { // 遍历所有值
              // Remember the value as a failure.
              if (failedKeys.put(v.v, true) != null) { // 将值标记为失败，如果键已存在则抛出异常
                throw new RuntimeException(v + " is already set"); // 抛出运行时异常，表示键已存在
              }
            }
            throw new ExpectedException("Error after READY"); // 抛出预期异常，表示就绪后发生错误
          }
          for (Value v : values) { // 遍历所有值
            // Remember the value as a success.
            if (emittedKeys.put(v.v, true) != null) { // 将值标记为成功，如果键已存在则抛出异常
              throw new RuntimeException(v + " is already set"); // 抛出运行时异常，表示键已存在
            }
          }
        }

        @Override // 重写接口方法
        public void emitNormalGroup(String parentKey, List<Value> values) throws Exception { // 发射正常组的方法
          emit(parentKey, values); // 调用私有发射方法处理正常组
        }

        @Override // 重写接口方法
        public void emitDelayedGroup(String fullKey, Value value) throws Exception { // 发射延迟组的方法
          emit(fullKey, Collections.singletonList(value)); // 调用私有发射方法处理延迟组，将单个值包装为列表
        }
      };
    }

    private Callable<Void> groupCommitterCaller( // 创建组提交调用者的方法，返回一个Callable任务
        GroupCommitter<String, String, String, String, String, Value> groupCommitter, // 参数：组提交器对象
        String childKey, // 参数：子键
        Value value) { // 参数：值对象
      return () -> { // 返回一个Lambda表达式，实现Callable接口
        String fullKey = null; // 声明完整键变量，初始化为null
        try { // 开始try块，捕获可能的异常
          // Reserve a slot to put a value later.
          fullKey = groupCommitter.reserve(childKey); // 在组提交器中预留一个槽位，返回完整键

          // Wait for a random duration following Gaussian (or normal) distribution.
          int waitInMillis = // 计算等待时间，基于高斯分布
              (int) // 强制转换为整型
                  (averageDurationBeforeReadyInMillis + rand.nextGaussian() * multiplexerInMillis); // 平均时间加上随机高斯分布偏移
          waitInMillis = Math.max(waitInMillis, averageDurationBeforeReadyInMillis); // 确保等待时间不小于平均值
          if (waitInMillis > 0) { // 如果等待时间大于0
            Uninterruptibles.sleepUninterruptibly(waitInMillis, TimeUnit.MILLISECONDS); // 不可中断地睡眠指定毫秒数
          }

          // Fail at a certain rate.
          if (errorBeforeReadyPercentage > rand.nextInt(100)) { // 如果随机数小于错误百分比，模拟准备阶段失败
            if (failedKeys.put(value.v, true) != null) { // 将值标记为失败，如果键已存在则抛出异常
              throw new RuntimeException(value.v + " is already set"); // 抛出运行时异常
            }
            throw new ExpectedException("Error before READY"); // 抛出预期异常，表示准备阶段发生错误
          }

          // Put the value in the slot and wait until the group is emitted.
          groupCommitter.ready(fullKey, value); // 将值放入槽位并等待组被发射
        } catch (Exception e) { // 捕获所有异常
          if (fullKey != null) { // 如果完整键不为null
            // Basically, removing unused slots here is recommended. But, in this test, slots
            // allocated for failed operations are left to see if the timeout mechanisms are working
            // well.
            // 基本上，建议在这里删除未使用的槽位。但是，在此测试中，为失败操作分配的槽位被保留以查看超时机制是否正常工作。
          }
          throw e; // 重新抛出异常
        }
        return null; // 返回null，表示任务完成
      };
    }

    private void exec(GroupCommitConfig groupCommitConfig) // 执行测试的方法，接收组提交配置
        throws ExecutionException, InterruptedException, TimeoutException { // 声明可能抛出的异常类型
      try (GroupCommitter<String, String, String, String, String, Value> groupCommitter = // 使用try-with-resources创建组提交器
          new GroupCommitter<>("test", groupCommitConfig, new MyKeyManipulator())) { // 创建GroupCommitter实例，传入名称、配置和键操作器
        groupCommitter.setEmitter(createEmitter()); // 设置发射器，用于实际执行组提交

        List<KeyAndFuture> futures = new ArrayList<>(); // 创建列表，存储键和Future的映射关系

        ExecutorService executorService = // 创建线程池执行器
            Executors.newFixedThreadPool( // 创建固定大小的线程池
                numOfThreads, new ThreadFactoryBuilder().setDaemon(true).build()); // 使用指定线程数和守护线程工厂
        try { // 开始try块，确保资源正确释放
          long startInMillis = System.currentTimeMillis(); // 记录测试开始时间（毫秒）
          for (int i = 0; i < numOfRequests; i++) { // 循环发送所有请求
            String childKey = String.format("%016d", i); // 格式化子键为16位数字字符串
            Value value = new Value("ORIG-KEY: " + childKey); // 创建值对象，包含原始键信息
            Callable<Void> groupCommitCaller = // 创建组提交调用者任务
                groupCommitterCaller(groupCommitter, childKey, value); // 调用方法创建Callable
            futures.add(new KeyAndFuture(childKey, executorService.submit(groupCommitCaller))); // 将任务提交到线程池并保存Future
          }

          // Check the futures.
          checkFutures(futures); // 检查所有Future的执行结果

          // Print the summary.
          printSummary(startInMillis); // 打印测试摘要信息

          // Check the results.
          checkResults(); // 检查测试结果是否正确

          // To see garbage groups remain.
          checkGarbage(groupCommitter); // 检查组提交器中是否有残留的垃圾组
        } finally { // finally块确保资源释放
          MoreExecutors.shutdownAndAwaitTermination(executorService, 10, TimeUnit.SECONDS); // 优雅关闭线程池，等待最多10秒
        }
      }
    }

    private void checkFutures(List<KeyAndFuture> futures) // 检查所有Future的方法，验证任务执行结果
        throws ExecutionException, TimeoutException, InterruptedException { // 声明可能抛出的异常类型
      for (KeyAndFuture kf : futures) { // 遍历所有键和Future
        try { // 开始try块，捕获可能的异常
          // System.err.println("Getting the future of " + kf.key);
          kf.future.get(40, TimeUnit.SECONDS); // 获取Future结果，最多等待40秒
        } catch (ExecutionException e) { // 捕获执行异常
          if (e.getCause() instanceof ExpectedException // 如果异常原因是预期异常
              || (e.getCause() instanceof GroupCommitException // 或者异常原因是组提交异常
                  && e.getCause().getCause() instanceof ExpectedException)) { // 且组提交异常的内部原因是预期异常
            // Expected ???
            // 预期的异常，不处理
          } else { // 如果不是预期异常
            throw e; // 重新抛出异常
          }
        } catch (ExpectedException e) { // 捕获预期异常
          // Expected.
          // 预期的异常，不处理
        } catch (TimeoutException e) { // 捕获超时异常
          System.out.println("Timeout: Key=" + kf.key); // 打印超时信息
          throw e; // 重新抛出超时异常
        }
      }
    }

    private void printSummary(long startInMillis) { // 打印测试摘要的方法
      long duration = System.currentTimeMillis() - startInMillis; // 计算测试持续时间（毫秒）
      int tps = (int) ((double) numOfRequests / (duration / 1000.0)); // 计算每秒事务数（TPS）
      System.err.println("Duration(ms): " + duration); // 输出持续时间
      System.err.println("TPS:          " + tps); // 输出TPS
      System.err.println("Retry:        " + retry.get()); // 输出重试次数
    }

    private void checkResults() { // 检查结果的方法，验证所有请求都被正确处理
      for (int i = 0; i < numOfRequests; i++) { // 遍历所有请求
        String expectedKey = key(i); // 获取预期的键
        if (!emittedKeys.containsKey(expectedKey) && !failedKeys.containsKey(expectedKey)) { // 如果键既不在成功列表也不在失败列表
          throw new AssertionError(expectedKey + " is not found"); // 抛出断言错误，表示键未找到
        }
      }
    }

    private void checkGarbage( // 检查垃圾的方法，验证组提交器中没有残留的未处理组
        GroupCommitter<String, String, String, String, String, Value> groupCommitter) { // 参数：组提交器对象
      boolean noGarbage = false; // 声明标志，表示是否有垃圾
      GroupCommitMetrics groupCommitMetrics = null; // 声明组提交指标变量
      for (int i = 0; i < 60; i++) { // 循环检查最多60次
        groupCommitMetrics = groupCommitter.getMetrics(); // 获取组提交指标
        if (!groupCommitMetrics.hasRemaining()) { // 如果没有剩余的组
          noGarbage = true; // 设置标志为true，表示没有垃圾
          break; // 退出循环
        }
        Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 等待1秒后再次检查
      }
      if (!noGarbage) { // 如果仍有垃圾
        throw new AssertionError("Some garbage remains in GroupCommitter. " + groupCommitMetrics); // 抛出断言错误，显示残留垃圾信息
      }
    }

    private String key(int i) { // 生成键的方法
      return "ORIG-KEY: " + String.format("%016d", i); // 返回格式化的键字符串
    }
  }
} // 类定义结束
