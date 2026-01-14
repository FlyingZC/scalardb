package com.scalar.db.util.groupcommit; // 声明包名，指定该测试类属于groupcommit工具包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava工具类，用于不可中断的睡眠操作

import com.scalar.db.util.groupcommit.BackgroundWorker.RetryMode; // 导入BackgroundWorker的重试模式枚举，定义不同的重试策略
import java.util.ArrayList; // 导入ArrayList集合类，用于存储测试过程中处理的项目列表
import java.util.List; // 导入List接口，定义列表类型
import java.util.concurrent.BlockingQueue; // 导入阻塞队列接口，用于线程安全的队列操作
import java.util.concurrent.LinkedBlockingQueue; // 导入链式阻塞队列实现，作为工作队列的具体实现
import java.util.concurrent.TimeUnit; // 导入时间单位枚举，用于指定时间单位
import java.util.function.Function; // 导入函数式接口，用于定义处理项目的函数
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入ExtendWith注解，用于扩展JUnit功能
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito扩展，用于模拟测试

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展启用模拟功能
class BackgroundWorkerTest { // BackgroundWorker测试类，用于测试后台工作线程的队列处理、重试机制和异常处理功能
  private static class TestableBackgroundWorker extends BackgroundWorker<String> { // 可测试的BackgroundWorker子类，继承自泛型BackgroundWorker<String>，用于在测试中控制行为
    private final Function<String, Boolean> func; // 定义处理项目的函数，接收String类型项目，返回Boolean表示处理是否成功

    TestableBackgroundWorker( // 可测试后台工作线程的构造函数
        int timeoutCheckIntervalMillis, RetryMode retryMode, Function<String, Boolean> func) { // 接收超时检查间隔、重试模式和处理函数作为参数
      super("test", timeoutCheckIntervalMillis, retryMode); // 调用父类构造函数，传入线程名称"test"、超时间隔和重试模式
      this.func = func; // 将传入的处理函数赋值给成员变量
    }

    @Override // 重写父类方法
    BlockingQueue<String> createQueue() { // 创建队列的方法，由子类提供具体的队列实现
      return new LinkedBlockingQueue<>(); // 返回一个链式阻塞队列实例，作为工作线程的队列
    }

    @Override // 重写父类方法
    boolean processItem(String item) { // 处理项目的方法，由子类定义具体的处理逻辑
      return func.apply(item); // 调用传入的函数处理项目，并返回处理结果
    }
  }

  @Test // 标记为测试方法
  void add_GivenReadyItem_ShouldAddAndProcessAndRemoveItWithoutWait() { // 测试方法：验证添加就绪项目时，工作线程能够立即处理并移除，无需等待
    // Arrange // 准备阶段：初始化测试数据和对象
    List<String> processedItems = new ArrayList<>(); // 创建一个列表用于记录被处理的项目
    try (TestableBackgroundWorker worker = // 使用try-with-resources创建可测试后台工作线程，确保测试结束后自动关闭
        new TestableBackgroundWorker( // 实例化可测试后台工作线程
            200, // 设置超时检查间隔为200毫秒
            RetryMode.KEEP_AT_HEAD, // 设置重试模式为KEEP_AT_HEAD，失败时保持在队列头部
            item -> { // 定义项目处理函数
              processedItems.add(item); // 将处理的项目添加到已处理列表中
              return true; // 返回true表示处理成功
            })) {

      // Act // 执行阶段：执行被测试的操作
      worker.add("item-1"); // 向工作队列添加第一个项目
      worker.add("item-2"); // 向工作队列添加第二个项目
      worker.add("item-3"); // 向工作队列添加第三个项目
      worker.add("item-4"); // 向工作队列添加第四个项目
      worker.add("item-5"); // 向工作队列添加第五个项目
      Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒，等待工作线程处理完所有项目

      // Assert // 断言阶段：验证测试结果

      // If the worker waited between each item, all the items shouldn't have been handled. // 如果工作线程在每个项目之间等待，那么所有项目不应该都被处理
      assertThat(processedItems.size()).isEqualTo(5); // 断言已处理项目数量为5，验证所有项目都被处理
      assertThat(processedItems.get(0)).isEqualTo("item-1"); // 断言第一个处理的项目是"item-1"，验证处理顺序正确
      assertThat(processedItems.get(1)).isEqualTo("item-2"); // 断言第二个处理的项目是"item-2"，验证处理顺序正确
      assertThat(processedItems.get(2)).isEqualTo("item-3"); // 断言第三个处理的项目是"item-3"，验证处理顺序正确
      assertThat(processedItems.get(3)).isEqualTo("item-4"); // 断言第四个处理的项目是"item-4"，验证处理顺序正确
      assertThat(processedItems.get(4)).isEqualTo("item-5"); // 断言第五个处理的项目是"item-5"，验证处理顺序正确
    }
  }

  @Test // 标记为测试方法
  void add_GivenNotReadyItemWithKeepAtHead_ShouldAddAndKeepItWithWait() { // 测试方法：验证添加未就绪项目且使用KEEP_AT_HEAD模式时，工作线程会重试并在重试之间等待
    // Arrange // 准备阶段：初始化测试数据和对象
    List<String> processedItems = new ArrayList<>(); // 创建一个列表用于记录被处理的项目
    try (TestableBackgroundWorker worker = // 使用try-with-resources创建可测试后台工作线程
        new TestableBackgroundWorker( // 实例化可测试后台工作线程
            200, // 设置超时检查间隔为200毫秒
            RetryMode.KEEP_AT_HEAD, // 设置重试模式为KEEP_AT_HEAD，失败时保持在队列头部
            item -> { // 定义项目处理函数
              processedItems.add(item); // 将处理的项目添加到已处理列表中
              return false; // 返回false表示处理失败，触发重试
            })) {
      // Act // 执行阶段：执行被测试的操作
      worker.add("item-1"); // 向工作队列添加第一个项目
      worker.add("item-2"); // 向工作队列添加第二个项目
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 不可中断地睡眠1000毫秒，等待工作线程进行多次重试

      // Assert // 断言阶段：验证测试结果
      assertThat(processedItems.size()).isGreaterThan(2); // 断言已处理项目数量大于2，验证发生了重试
      // If the worker didn't wait between each item, too many retries should have occurred. // 如果工作线程在每个项目之间没有等待，应该会发生过多的重试
      assertThat(processedItems.size()).isLessThan(10); // 断言已处理项目数量小于10，验证重试之间有等待间隔
      assertThat(processedItems.get(0)).isEqualTo("item-1"); // 断言第一个处理的项目是"item-1"，验证KEEP_AT_HEAD模式保持项目在头部
      assertThat(processedItems.get(1)).isEqualTo("item-1"); // 断言第二个处理的项目仍是"item-1"，验证项目一直保持在队列头部被重试
    }
  }

  @Test // 标记为测试方法
  void add_GivenNotReadyItemWithMoveToTail_ShouldAddAndKeepIt() { // 测试方法：验证添加未就绪项目且使用RE_ENQUEUE模式时，工作线程会将项目移到队列尾部
    // Arrange // 准备阶段：初始化测试数据和对象
    List<String> processedItems = new ArrayList<>(); // 创建一个列表用于记录被处理的项目
    try (TestableBackgroundWorker worker = // 使用try-with-resources创建可测试后台工作线程
        new TestableBackgroundWorker( // 实例化可测试后台工作线程
            200, // 设置超时检查间隔为200毫秒
            RetryMode.RE_ENQUEUE, // 设置重试模式为RE_ENQUEUE，失败时重新入队到尾部
            item -> { // 定义项目处理函数
              processedItems.add(item); // 将处理的项目添加到已处理列表中
              return false; // 返回false表示处理失败，触发重新入队
            })) {
      // Act // 执行阶段：执行被测试的操作
      worker.add("item-1"); // 向工作队列添加第一个项目
      worker.add("item-2"); // 向工作队列添加第二个项目
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 不可中断地睡眠1000毫秒，等待工作线程进行多次处理

      // Assert // 断言阶段：验证测试结果
      assertThat(processedItems.size()).isGreaterThan(2); // 断言已处理项目数量大于2，验证发生了重新入队和处理
      // If the worker didn't wait between each item, too many retries should have occurred. // 如果工作线程在每个项目之间没有等待，应该会发生过多的重试
      assertThat(processedItems.size()).isLessThan(10); // 断言已处理项目数量小于10，验证处理之间有等待间隔
      assertThat(processedItems.get(0)).isEqualTo("item-1"); // 断言第一个处理的项目是"item-1"，验证初始处理顺序
      assertThat(processedItems.get(1)).isEqualTo("item-2"); // 断言第二个处理的项目是"item-2"，验证"item-1"重新入队后"item-2"开始处理
    }
  }

  @Test // 标记为测试方法
  void add_GivenFailingItem_ShouldRetryItWithWait() { // 测试方法：验证添加抛出异常的项目时，工作线程会进行重试并在重试之间等待
    // Arrange // 准备阶段：初始化测试数据和对象
    List<String> processedItems = new ArrayList<>(); // 创建一个列表用于记录被处理的项目
    try (TestableBackgroundWorker worker = // 使用try-with-resources创建可测试后台工作线程
        new TestableBackgroundWorker( // 实例化可测试后台工作线程
            200, // 设置超时检查间隔为200毫秒
            RetryMode.KEEP_AT_HEAD, // 设置重试模式为KEEP_AT_HEAD，异常时保持在队列头部
            item -> { // 定义项目处理函数
              processedItems.add(item); // 将处理的项目添加到已处理列表中
              throw new RuntimeException("Something is wrong"); // 抛出运行时异常，模拟处理失败
            })) {
      // Act // 执行阶段：执行被测试的操作
      worker.add("item-1"); // 向工作队列添加第一个项目
      worker.add("item-2"); // 向工作队列添加第二个项目
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 不可中断地睡眠1000毫秒，等待工作线程进行多次重试

      // Assert // 断言阶段：验证测试结果
      assertThat(processedItems.size()).isGreaterThan(2); // 断言已处理项目数量大于2，验证发生了异常重试
      // If the worker didn't wait after the failure, too many retries should have occurred. // 如果工作线程在失败后没有等待，应该会发生过多的重试
      assertThat(processedItems.size()).isLessThan(10); // 断言已处理项目数量小于10，验证异常重试之间有等待间隔
      assertThat(processedItems.get(0)).isEqualTo("item-1"); // 断言第一个处理的项目是"item-1"，验证异常处理
      assertThat(processedItems.get(1)).isEqualTo("item-1"); // 断言第二个处理的项目仍是"item-1"，验证项目在异常后保持在队列头部被重试
    }
  }
}