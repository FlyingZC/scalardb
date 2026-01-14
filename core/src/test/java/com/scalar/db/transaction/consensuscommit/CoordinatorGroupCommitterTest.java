package com.scalar.db.transaction.consensuscommit; // 测试类所在的包声明,位于consensuscommit事务模块下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库,用于编写更具可读性的断言语句
import static org.mockito.ArgumentMatchers.any; // 导入Mockito匹配器,用于匹配任意参数
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito匹配器,用于匹配指定值的参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法,用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证器,用于验证某个方法从未被调用
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法,用于验证mock对象的行为

import com.scalar.db.transaction.consensuscommit.CoordinatorGroupCommitter.CoordinatorGroupCommitKeyManipulator; // 导入协调器组提交器的键操作器,用于处理父子事务ID的生成和解析
import com.scalar.db.util.groupcommit.Emittable; // 导入可发射接口,定义了组提交时发射事务上下文的行为
import com.scalar.db.util.groupcommit.GroupCommitConfig; // 导入组提交配置类,用于配置组提交的各种参数(如组大小、超时时间等)
import java.util.ArrayList; // 导入ArrayList动态数组类,用于存储Future对象
import java.util.HashSet; // 导入HashSet集合类,用于存储不重复的父键
import java.util.List; // 导入List接口,定义了列表数据结构
import java.util.Set; // 导入Set接口,定义了集合数据结构
import java.util.UUID; // 导入UUID工具类,用于生成通用唯一标识符
import java.util.concurrent.ExecutorService; // 导入执行器服务接口,用于管理异步任务的执行
import java.util.concurrent.Executors; // 导入Executors工厂类,用于创建线程池
import java.util.concurrent.Future; // 导入Future接口,表示异步计算的结果
import java.util.concurrent.TimeUnit; // 导入时间单位枚举,用于指定时间间隔的单位
import org.junit.jupiter.api.Nested; // 导入Jupiter的Nested注解,用于创建嵌套的测试类,提高测试代码的组织性
import org.junit.jupiter.api.Test; // 导入Jupiter的Test注解,标识测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入Jupiter的ExtendWith注解,用于注册测试扩展
import org.mockito.ArgumentCaptor; // 导入Mockito的参数捕获器,用于捕获方法调用时的参数值
import org.mockito.Captor; // 导入Mockito的Captor注解,用于自动创建参数捕获器
import org.mockito.Mock; // 导入Mockito的Mock注解,用于自动创建模拟对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito的Jupiter扩展,用于集成Mockito到JUnit 5

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展,支持@Mock和@Captor等注解的自动初始化
class CoordinatorGroupCommitterTest { // 测试类,用于测试CoordinatorGroupCommitter(协调器组提交器)的功能,该类负责协调多个事务的批量提交以提高性能
  private final CoordinatorGroupCommitKeyManipulator keyManipulator = // 创建键操作器实例,用于生成和解析组提交的父子键
      new CoordinatorGroupCommitKeyManipulator(); // 键操作器负责将子事务ID转换为完整事务ID,以及从完整事务ID中提取父键和子键
  @Mock private Emittable<String, String, TransactionContext> emitter; // 模拟的可发射对象,用于验证组提交时是否正确调用了发射方法
  @Captor private ArgumentCaptor<List<TransactionContext>> contextsArgumentCaptor; // 参数捕获器,用于捕获emitNormalGroup方法调用时的TransactionContext列表参数
  @Captor private ArgumentCaptor<TransactionContext> contextArgumentCaptor; // 参数捕获器,用于捕获emitDelayedGroup方法调用时的TransactionContext参数

  @Test // 标识这是一个测试方法
  void reserve_GivenArbitraryChildTxId_ShouldReturnFullTxId() throws Exception { // 测试reserve方法:给定任意子事务ID,应该返回完整事务ID(父键$子键格式)
    try (CoordinatorGroupCommitter groupCommitter = // 使用try-with-resources创建组提交器实例,确保资源正确释放
        new CoordinatorGroupCommitter(new GroupCommitConfig(2, 100, 400, 60000, 10))) { // 创建组提交器并配置:组大小2,等待100ms,延迟400ms,超时60000ms,延迟槽10个
      groupCommitter.setEmitter(emitter); // 设置模拟的发射器到组提交器,用于后续验证发射行为
      // Arrange // 准备阶段:创建测试数据
      String childTxId1 = UUID.randomUUID().toString(); // 生成第一个子事务ID(随机UUID)
      String childTxId2 = UUID.randomUUID().toString(); // 生成第二个子事务ID(随机UUID)
      String childTxId3 = UUID.randomUUID().toString(); // 生成第三个子事务ID(随机UUID)
      String childTxId4 = UUID.randomUUID().toString(); // 生成第四个子事务ID(随机UUID)

      // Act // 执行阶段:调用被测试的方法
      String fullTxId1 = groupCommitter.reserve(childTxId1); // 为第一个子事务ID预留并生成完整事务ID
      String fullTxId2 = groupCommitter.reserve(childTxId2); // 为第二个子事务ID预留并生成完整事务ID
      String fullTxId3 = groupCommitter.reserve(childTxId3); // 为第三个子事务ID预留并生成完整事务ID
      String fullTxId4 = groupCommitter.reserve(childTxId4); // 为第四个子事务ID预留并生成完整事务ID

      // Assert // 断言阶段:验证结果是否符合预期
      assertThat(keyManipulator.isFullKey(fullTxId1)).isTrue(); // 验证第一个完整事务ID是合法的完整键格式
      assertThat(keyManipulator.isFullKey(fullTxId2)).isTrue(); // 验证第二个完整事务ID是合法的完整键格式
      assertThat(keyManipulator.isFullKey(fullTxId3)).isTrue(); // 验证第三个完整事务ID是合法的完整键格式
      assertThat(keyManipulator.isFullKey(fullTxId4)).isTrue(); // 验证第四个完整事务ID是合法的完整键格式
      assertThat(keyManipulator.keysFromFullKey(fullTxId1).childKey).isEqualTo(childTxId1); // 验证从第一个完整事务ID中提取的子键等于原始子事务ID
      assertThat(keyManipulator.keysFromFullKey(fullTxId2).childKey).isEqualTo(childTxId2); // 验证从第二个完整事务ID中提取的子键等于原始子事务ID
      assertThat(keyManipulator.keysFromFullKey(fullTxId3).childKey).isEqualTo(childTxId3); // 验证从第三个完整事务ID中提取的子键等于原始子事务ID
      assertThat(keyManipulator.keysFromFullKey(fullTxId4).childKey).isEqualTo(childTxId4); // 验证从第四个完整事务ID中提取的子键等于原始子事务ID
      assertThat(keyManipulator.keysFromFullKey(fullTxId1).parentKey) // 验证第一个和第二个完整事务ID的父键相同(因为配置的组大小为2,它们会被分配到同一组)
          .isEqualTo(keyManipulator.keysFromFullKey(fullTxId2).parentKey); // 断言父键相等
      assertThat(keyManipulator.keysFromFullKey(fullTxId3).parentKey) // 验证第三个和第四个完整事务ID的父键相同(它们组成了第二组)
          .isEqualTo(keyManipulator.keysFromFullKey(fullTxId4).parentKey); // 断言父键相等
      assertThat(keyManipulator.keysFromFullKey(fullTxId1).parentKey) // 验证第一组的父键与第二组的父键不同(不同组的父键应该不同)
          .isNotEqualTo(keyManipulator.keysFromFullKey(fullTxId3).parentKey); // 断言父键不相等
      verify(emitter, never()).emitNormalGroup(any(), any()); // 验证发射器的emitNormalGroup方法从未被调用(因为只是reserve,还没有ready)
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证发射器的emitDelayedGroup方法从未被调用(因为只是reserve,还没有ready)

      groupCommitter.remove(fullTxId1); // 清理资源:移除第一个完整事务ID
      groupCommitter.remove(fullTxId2); // 清理资源:移除第二个完整事务ID
      groupCommitter.remove(fullTxId3); // 清理资源:移除第三个完整事务ID
      groupCommitter.remove(fullTxId4); // 清理资源:移除第四个完整事务ID
    } // try-with-resources自动关闭组提交器
  } // 测试方法结束

  @Test // 标识这是一个测试方法
  void ready_GivenArbitrarySnapshot_ShouldWaitUntilGroupCommitted() throws Exception { // 测试ready方法:给定任意快照(事务上下文),应该等待直到组提交完成
    try (CoordinatorGroupCommitter groupCommitter = // 使用try-with-resources创建组提交器实例
        new CoordinatorGroupCommitter(new GroupCommitConfig(2, 1000, 1000, 60000, 10))) { // 创建组提交器:组大小2,等待1000ms,延迟1000ms,超时60000ms,延迟槽10个
      groupCommitter.setEmitter(emitter); // 设置模拟的发射器
      // Arrange // 准备阶段:创建测试数据
      String childTxId1 = UUID.randomUUID().toString(); // 生成四个子事务ID
      String childTxId2 = UUID.randomUUID().toString();
      String childTxId3 = UUID.randomUUID().toString();
      String childTxId4 = UUID.randomUUID().toString();

      String fullTxId1 = groupCommitter.reserve(childTxId1); // 为子事务ID预留并生成完整事务ID
      String fullTxId2 = groupCommitter.reserve(childTxId2);
      String fullTxId3 = groupCommitter.reserve(childTxId3);
      String fullTxId4 = groupCommitter.reserve(childTxId4);

      TransactionContext context1 = mock(TransactionContext.class); // 创建四个模拟的事务上下文对象
      TransactionContext context2 = mock(TransactionContext.class);
      TransactionContext context3 = mock(TransactionContext.class);
      TransactionContext context4 = mock(TransactionContext.class);

      // Act // 执行阶段:并发调用ready方法模拟多个事务准备提交
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池,用于并发执行任务
      List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表,用于跟踪异步任务的执行结果
      futures.add( // 提交第一个异步任务:将fullTxId1标记为ready
          executorService.submit( // 提交任务到线程池
              () -> { // 使用Lambda表达式定义任务
                groupCommitter.ready(fullTxId1, context1); // 调用ready方法,标记事务1准备提交
                return null; // 返回null因为Future类型是Void
              })); // 任务定义结束
      futures.add( // 提交第二个异步任务:将fullTxId2标记为ready
          executorService.submit(
              () -> {
                groupCommitter.ready(fullTxId2, context2); // 调用ready方法,标记事务2准备提交
                return null;
              }));
      futures.add( // 提交第三个异步任务:将fullTxId3标记为ready
          executorService.submit(
              () -> {
                groupCommitter.ready(fullTxId3, context3); // 调用ready方法,标记事务3准备提交
                return null;
              }));
      futures.add( // 提交第四个异步任务:将fullTxId4标记为ready
          executorService.submit(
              () -> {
                groupCommitter.ready(fullTxId4, context4); // 调用ready方法,标记事务4准备提交
                return null;
              }));
      executorService.shutdown(); // 关闭线程池,不再接受新任务

      // Assert // 断言阶段:验证组提交行为
      for (Future<Void> future : futures) { // 遍历所有Future对象
        future.get(10, TimeUnit.SECONDS); // 等待任务完成,超时10秒(确保所有ready操作都完成)
      }
      verify(emitter) // 验证发射器被调用了一次emitNormalGroup方法(第一组:事务1和2)
          .emitNormalGroup( // 验证调用emitNormalGroup方法
              eq(keyManipulator.keysFromFullKey(fullTxId1).parentKey), // 匹配的第一个参数是fullTxId1的父键
              contextsArgumentCaptor.capture()); // 捕获第二个参数(TransactionContext列表)
      assertThat(contextsArgumentCaptor.getValue()).containsOnly(context1, context2); // 验证捕获的上下文列表只包含context1和context2(第一组)
      verify(emitter) // 验证发射器被调用了一次emitNormalGroup方法(第二组:事务3和4)
          .emitNormalGroup(
              eq(keyManipulator.keysFromFullKey(fullTxId3).parentKey), // 匹配的第一个参数是fullTxId3的父键
              contextsArgumentCaptor.capture()); // 捕获第二个参数
      assertThat(contextsArgumentCaptor.getValue()).containsOnly(context3, context4); // 验证捕获的上下文列表只包含context3和context4(第二组)
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证emitDelayedGroup方法从未被调用(因为所有事务都正常成组提交)
    } // try-with-resources自动关闭组提交器
  } // 测试方法结束

  @Test // 标识这是一个测试方法
  void ready_GivenArbitrarySnapshotWithSomeDelay_ShouldWaitUntilSeparatelyGroupCommitted() // 测试ready方法:给定有延迟的快照,应该等待直到分别组提交(即部分事务因为延迟超时而单独提交)
      throws Exception { // 可能抛出异常
    try (CoordinatorGroupCommitter groupCommitter = // 使用try-with-resources创建组提交器实例
        new CoordinatorGroupCommitter(new GroupCommitConfig(2, 500, 500, 60000, 10))) { // 创建组提交器:组大小2,等待500ms,延迟500ms(较短的超时时间)
      groupCommitter.setEmitter(emitter); // 设置模拟的发射器
      // Arrange // 准备阶段:创建测试数据
      String childTxId1 = UUID.randomUUID().toString(); // 生成两个子事务ID
      String childTxId2 = UUID.randomUUID().toString();

      String fullTxId1 = groupCommitter.reserve(childTxId1); // 为子事务ID预留并生成完整事务ID
      String fullTxId2 = groupCommitter.reserve(childTxId2);

      TransactionContext context1 = mock(TransactionContext.class); // 创建两个模拟的事务上下文对象
      TransactionContext context2 = mock(TransactionContext.class);

      // Act // 执行阶段:模拟有延迟的并发ready调用
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池
      List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表
      futures.add( // 提交第一个异步任务:立即将fullTxId1标记为ready
          executorService.submit(
              () -> {
                groupCommitter.ready(fullTxId1, context1); // 立即调用ready方法
                return null;
              }));
      // Sleep to trigger some timeouts in the group commit. // 睡眠以触发组提交中的超时
      TimeUnit.MILLISECONDS.sleep(1000); // 睡眠1000毫秒(超过等待时间500ms,导致事务1因为等待超时而单独提交)
      futures.add( // 提交第二个异步任务:延迟后提交fullTxId2
          executorService.submit(
              () -> {
                groupCommitter.ready(fullTxId2, context2); // 延迟调用ready方法
                return null;
              }));
      executorService.shutdown(); // 关闭线程池

      // Assert // 断言阶段:验证分别组提交行为
      for (Future<Void> future : futures) { // 遍历所有Future对象
        future.get(10, TimeUnit.SECONDS); // 等待任务完成,超时10秒
      }
      verify(emitter) // 验证发射器被调用了一次emitNormalGroup方法(事务1因为超时单独提交)
          .emitNormalGroup(
              eq(keyManipulator.keysFromFullKey(fullTxId1).parentKey), // 匹配父键
              contextsArgumentCaptor.capture()); // 捕获上下文列表
      assertThat(contextsArgumentCaptor.getValue()).containsOnly(context1); // 验证只包含context1(事务1单独提交)
      verify(emitter).emitDelayedGroup(eq(fullTxId2), contextArgumentCaptor.capture()); // 验证emitDelayedGroup方法被调用(事务2作为延迟事务提交)
      assertThat(contextArgumentCaptor.getValue()).isEqualTo(context2); // 验证捕获的上下文是context2
    } // try-with-resources自动关闭组提交器
  } // 测试方法结束

  @Test // 标识这是一个测试方法
  void remove_GivenOneOfFullTxIds_ShouldRemoveItAndProceedTheOther() throws Exception { // 测试remove方法:给定其中一个完整事务ID,应该移除它并让另一个事务继续处理
    try (CoordinatorGroupCommitter groupCommitter = // 使用try-with-resources创建组提交器实例
        new CoordinatorGroupCommitter(new GroupCommitConfig(2, 4000, 4000, 60000, 10))) { // 创建组提交器:组大小2,等待4000ms,延迟4000ms(较长的超时时间)
      groupCommitter.setEmitter(emitter); // 设置模拟的发射器
      // Arrange // 准备阶段:创建测试数据
      String childTxId1 = UUID.randomUUID().toString(); // 生成两个子事务ID
      String childTxId2 = UUID.randomUUID().toString();

      String fullTxId1 = groupCommitter.reserve(childTxId1); // 为子事务ID预留并生成完整事务ID
      String fullTxId2 = groupCommitter.reserve(childTxId2);

      TransactionContext context = mock(TransactionContext.class); // 创建一个模拟的事务上下文对象

      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池
      List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表
      futures.add( // 提交异步任务:将fullTxId2标记为ready
          executorService.submit(
              () -> {
                groupCommitter.ready(fullTxId2, context); // 调用ready方法,标记事务2准备提交
                return null;
              }));
      executorService.shutdown(); // 关闭线程池

      // Act // 执行阶段:移除fullTxId1
      groupCommitter.remove(fullTxId1); // 移除第一个完整事务ID(事务1不再需要提交)

      // Assert // 断言阶段:验证事务2能够正常提交
      for (Future<Void> future : futures) { // 遍历所有Future对象
        // Short timeout is enough since there is no delayed transaction. // 短超时就足够了,因为没有延迟事务
        future.get(1, TimeUnit.SECONDS); // 等待任务完成,超时1秒(事务2应该快速完成)
      }
      verify(emitter) // 验证发射器被调用了一次emitNormalGroup方法(事务2单独提交)
          .emitNormalGroup(
              eq(keyManipulator.keysFromFullKey(fullTxId2).parentKey), // 匹配父键
              contextsArgumentCaptor.capture()); // 捕获上下文列表
      assertThat(contextsArgumentCaptor.getValue()).containsOnly(context); // 验证只包含context(事务2单独提交)
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证emitDelayedGroup方法从未被调用(没有延迟事务)
    } // try-with-resources自动关闭组提交器
  } // 测试方法结束

  @Test // 标识这是一个测试方法
  void remove_GivenAllFullTxIds_ShouldRemoveAll() throws Exception { // 测试remove方法:给定所有完整事务ID,应该全部移除
    try (CoordinatorGroupCommitter groupCommitter = // 使用try-with-resources创建组提交器实例
        new CoordinatorGroupCommitter(new GroupCommitConfig(2, 500, 500, 60000, 10))) { // 创建组提交器:组大小2,等待500ms,延迟500ms
      groupCommitter.setEmitter(emitter); // 设置模拟的发射器
      // Arrange // 准备阶段:创建测试数据
      String childTxId1 = UUID.randomUUID().toString(); // 生成两个子事务ID
      String childTxId2 = UUID.randomUUID().toString();

      String fullTxId1 = groupCommitter.reserve(childTxId1); // 为子事务ID预留并生成完整事务ID
      String fullTxId2 = groupCommitter.reserve(childTxId2);

      // Act // 执行阶段:移除所有完整事务ID
      groupCommitter.remove(fullTxId1); // 移除第一个完整事务ID
      groupCommitter.remove(fullTxId2); // 移除第二个完整事务ID
      TimeUnit.MILLISECONDS.sleep(1000); // 睡眠1000毫秒,确保有时间触发任何可能的组提交

      // Assert // 断言阶段:验证没有任何发射操作发生
      verify(emitter, never()).emitNormalGroup(any(), any()); // 验证emitNormalGroup方法从未被调用(所有事务都被移除)
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证emitDelayedGroup方法从未被调用(没有延迟事务)
    } // try-with-resources自动关闭组提交器
  } // 测试方法结束

  @SuppressWarnings("ClassCanBeStatic") // 抑制警告:嵌套类可以是静态的(这里有意使用非静态以访问外部类的成员)
  @Nested // 标识这是一个嵌套测试类,用于组织相关的测试方法
  class CoordinatorGroupCommitKeyManipulatorTest { // 嵌套测试类,用于测试CoordinatorGroupCommitKeyManipulator(协调器组提交键操作器)的功能
    private final CoordinatorGroupCommitKeyManipulator keyManipulator = // 创建键操作器实例
        new CoordinatorGroupCommitKeyManipulator(); // 用于测试键的生成、验证和解析功能

    @Test // 标识这是一个测试方法
    void isFullKey_GivenValidFullKey_ShouldReturnTrue() { // 测试isFullKey方法:给定有效的完整键,应该返回true
      // Arrange // 准备阶段:创建测试数据
      String childTxId = UUID.randomUUID().toString(); // 生成一个子事务ID

      // Act // 执行阶段:调用isFullKey方法验证各种有效格式
      // Assert // 断言阶段:验证结果
      assertThat(keyManipulator.isFullKey("012345678901234567890123$" + childTxId)).isTrue(); // 验证24位数字+分隔符+子键是有效的完整键
      assertThat(keyManipulator.isFullKey("abcdefghijklmnopqrstuvwx$" + childTxId)).isTrue(); // 验证24位小写字母+分隔符+子键是有效的完整键
      assertThat(keyManipulator.isFullKey("cdefghijklmnopqrstuvwxyz$" + childTxId)).isTrue(); // 验证24位小写字母+分隔符+子键是有效的完整键
      assertThat(keyManipulator.isFullKey("ABCDEFGHIJKLMNOPQRSTUVWX$" + childTxId)).isTrue(); // 验证24位大写字母+分隔符+子键是有效的完整键
      assertThat(keyManipulator.isFullKey("CDEFGHIJKLMNOPQRSTUVWXYZ$" + childTxId)).isTrue(); // 验证24位大写字母+分隔符+子键是有效的完整键
      assertThat(keyManipulator.isFullKey("0123456789abcdefghijWXYZ$" + childTxId)).isTrue(); // 验证24位混合字符+分隔符+子键是有效的完整键
    } // 测试方法结束

    @Test // 标识这是一个测试方法
    void isFullKey_GivenInvalidFullKey_ShouldReturnFalse() { // 测试isFullKey方法:给定无效的完整键,应该返回false
      // Arrange // 准备阶段:创建测试数据
      String childTxId = UUID.randomUUID().toString(); // 生成一个子事务ID

      // Act // 执行阶段:调用isFullKey方法验证各种无效格式
      // Assert // 断言阶段:验证结果
      assertThat(keyManipulator.isFullKey("01234567890123456789012$" + childTxId)).isFalse(); // 验证23位字符+分隔符+子键是无效的(父键长度不足24位)
      assertThat(keyManipulator.isFullKey("0123456789012345678901234$" + childTxId)).isFalse(); // 验证25位字符+分隔符+子键是无效的(父键长度超过24位)
      assertThat(keyManipulator.isFullKey("012345678901234567890123" + childTxId)).isFalse(); // 验证24位字符+子键(无分隔符)是无效的
      assertThat(keyManipulator.isFullKey("0123456789012345678901234" + childTxId)).isFalse(); // 验证25位字符+子键(无分隔符)是无效的
    } // 测试方法结束

    @Test // 标识这是一个测试方法
    void generateParentKey_ShouldReturnProperValue() { // 测试generateParentKey方法:应该返回正确的值(24位字母数字字符)
      // Arrange // 准备阶段:设置测试次数
      int n = 10000; // 测试10000次

      // Act // 执行阶段:循环生成父键
      // Assert // 断言阶段:验证生成的父键格式正确
      for (int i = 0; i < n; i++) { // 循环n次
        String parentKey = keyManipulator.generateParentKey(); // 生成一个父键
        assertThat(parentKey).hasSize(24); // 验证父键长度为24位
        for (int j = 0; j < parentKey.length(); j++) { // 遍历父键的每个字符
          char c = parentKey.charAt(j); // 获取当前字符
          assertThat((c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) // 验证字符是数字0-9或大写字母A-Z或小写字母a-z
              .isTrue(); // 断言为true
        } // 字符验证循环结束
      } // 生成循环结束
    } // 测试方法结束

    @Test // 标识这是一个测试方法
    void generateParentKey_EvenWhenExecutingManyTime_ShouldNotReturnSameValue() { // 测试generateParentKey方法:即使执行多次,也不应该返回相同的值(验证唯一性)
      // Arrange // 准备阶段:设置测试次数和集合
      int n = 10000; // 测试10000次
      Set<String> parentKeys = new HashSet<>(); // 创建HashSet集合用于存储父键(自动去重)

      // Act // 执行阶段:循环生成父键并添加到集合
      // Assert // 断言阶段:验证所有父键都是唯一的
      for (int i = 0; i < n; i++) { // 循环n次
        assertThat(parentKeys.add(keyManipulator.generateParentKey())).isTrue(); // 将生成的父键添加到集合,断言每次都成功添加(即没有重复)
      } // 循环结束
      assertThat(parentKeys).hasSize(n); // 验证集合大小为n(说明所有父键都是唯一的)
    } // 测试方法结束

    @Test // 标识这是一个测试方法
    void fullKey_GivenArbitraryParentKeyAndChildKey_ShouldReturnProperValue() { // 测试fullKey方法:给定任意父键和子键,应该返回正确的值(父键$子键格式)
      // Arrange // 准备阶段:创建测试数据
      String parentKey = keyManipulator.generateParentKey(); // 生成一个父键
      String childKey = UUID.randomUUID().toString(); // 生成一个子键

      // Act // 执行阶段:调用fullKey方法生成完整键
      // Assert // 断言阶段:验证完整键格式正确
      assertThat(keyManipulator.fullKey(parentKey, childKey)).isEqualTo(parentKey + "$" + childKey); // 验证完整键等于父键+$+子键
    } // 测试方法结束
  } // 嵌套测试类结束
} // 测试类结束