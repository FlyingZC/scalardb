package com.scalar.db.storage.cosmos;

import com.google.common.collect.ImmutableList;
import com.scalar.db.api.Result;
import com.scalar.db.common.AbstractScanner;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe
public final class SingleRecordScanner extends AbstractScanner { // 单记录扫描器类，用于Cosmos DB存储实现中扫描单条记录，继承自抽象扫描器基类，标记为非线程安全

  @Nullable private Record record; // 存储单条Cosmos DB记录，可能为null，用于表示是否还有记录可读取
  private final ResultInterpreter resultInterpreter; // 结果解释器，用于将Cosmos DB的Record对象转换为ScalarDB的Result对象

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public SingleRecordScanner(@Nullable Record record, ResultInterpreter resultInterpreter) { // 构造函数，初始化单记录扫描器，传入可空的记录对象和结果解释器
    this.record = record; // 将传入的记录对象赋值给成员变量
    this.resultInterpreter = resultInterpreter; // 将传入的结果解释器赋值给成员变量
  }

  @Override
  @Nonnull
  public Optional<Result> one() { // 获取单条结果的方法，返回包含Result的Optional对象，标记为非空返回值
    if (record != null) { // 检查记录是否不为null，表示还有记录可读取
      Optional<Result> ret = Optional.of(resultInterpreter.interpret(record)); // 使用结果解释器将记录转换为Result对象，并包装成Optional返回
      record = null; // 将记录置为null，表示记录已被消费，防止重复读取
      return ret; // 返回包含Result的Optional对象
    } else { // 记录为null的情况
      return Optional.empty(); // 返回空的Optional对象，表示没有更多记录
    }
  }

  @Override
  @Nonnull
  public List<Result> all() { // 获取所有结果的方法，返回Result列表，标记为非空返回值
    if (record != null) { // 检查记录是否不为null，表示还有记录可读取
      List<Result> ret = ImmutableList.of(resultInterpreter.interpret(record)); // 使用结果解释器将记录转换为Result对象，并创建不可变列表返回
      record = null; // 将记录置为null，表示记录已被消费，防止重复读取
      return ret; // 返回包含单个Result的不可变列表
    } else { // 记录为null的情况
      return Collections.emptyList(); // 返回空的不可变列表，表示没有更多记录
    }
  }

  @Override
  public void close() {} // 关闭扫描器的方法，由于单记录扫描器不需要释放资源，因此实现为空方法
}
