package com.scalar.db.common;

import com.scalar.db.api.CrudOperable;
import com.scalar.db.api.Result;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;

public class BatchResultImpl implements CrudOperable.BatchResult { // 批操作结果实现类，实现了CrudOperable.BatchResult接口，用于统一表示不同类型批操作的执行结果（PUT/INSERT/UPDATE/UPSERT/DELETE/GET/SCAN），采用不可变对象设计模式。

  public static final BatchResultImpl PUT_BATCH_RESULT = new BatchResultImpl(Type.PUT); // PUT批操作的预定义结果单例，用于表示PUT批操作的执行结果，Type.PUT标识操作类型为PUT。
  public static final BatchResultImpl INSERT_BATCH_RESULT = new BatchResultImpl(Type.INSERT); // INSERT批操作的预定义结果单例，用于表示INSERT批操作的执行结果，Type.INSERT标识操作类型为INSERT。
  public static final BatchResultImpl UPDATE_BATCH_RESULT = new BatchResultImpl(Type.UPDATE); // UPDATE批操作的预定义结果单例，用于表示UPDATE批操作的执行结果，Type.UPDATE标识操作类型为UPDATE。
  public static final BatchResultImpl UPSERT_BATCH_RESULT = new BatchResultImpl(Type.UPSERT); // UPSERT批操作的预定义结果单例，用于表示UPSERT批操作的执行结果，Type.UPSERT标识操作类型为UPSERT（存在则更新，不存在则插入）。
  public static final BatchResultImpl DELETE_BATCH_RESULT = new BatchResultImpl(Type.DELETE); // DELETE批操作的预定义结果单例，用于表示DELETE批操作的执行结果，Type.DELETE标识操作类型为DELETE。

  private final Type type; // 批操作的类型，用于标识当前结果是哪种批操作（PUT/INSERT/UPDATE/UPSERT/DELETE/GET/SCAN）的结果，final确保不可变性。

  @Nullable private final Optional<Result> getResult; // GET批操作的结果，使用Optional包装Result以明确表示可能为空的情况，@Nullable表示该字段可能为null（仅用于非GET操作时）。
  @Nullable private final List<Result> scanResult; // SCAN批操作的结果，包含扫描返回的多个Result记录列表，@Nullable表示该字段可能为null（仅用于非SCAN操作时）。

  private BatchResultImpl(Type type) { // 私有构造函数，用于创建不含具体结果的批操作结果对象（仅用于PUT/INSERT/UPDATE/UPSERT/DELETE等写操作），type参数指定批操作类型。
    this.type = type; // 初始化批操作类型字段。
    this.getResult = null; // 将GET结果字段设为null，因为此构造函数用于非GET操作。
    this.scanResult = null; // 将SCAN结果字段设为null，因为此构造函数用于非SCAN操作。
  }

  public BatchResultImpl(Optional<Result> getResult) { // 公有构造函数，用于创建包含GET结果的批操作结果对象，getResult参数为GET操作返回的结果（Optional包装）。
    this.type = Type.GET; // 初始化批操作类型为GET。
    this.getResult = Objects.requireNonNull(getResult); // 初始化GET结果字段，使用requireNonNull确保getResult参数不为null。
    this.scanResult = null; // 将SCAN结果字段设为null，因为此构造函数用于GET操作。
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告EI_EXPOSE_REP2（将可变内部状态暴露给调用者），这里直接暴露scanResult引用，调用者可以修改列表内容，这是设计决策。
  public BatchResultImpl(List<Result> scanResult) { // 公有构造函数，用于创建包含SCAN结果的批操作结果对象，scanResult参数为SCAN操作返回的结果列表。
    this.type = Type.SCAN; // 初始化批操作类型为SCAN。
    this.getResult = null; // 将GET结果字段设为null，因为此构造函数用于SCAN操作。
    this.scanResult = Objects.requireNonNull(scanResult); // 初始化SCAN结果字段，使用requireNonNull确保scanResult参数不为null。
  }

  @Override
  public Type getType() { // 获取批操作的类型，返回Type枚举值表示当前结果是哪种批操作的结果。
    return type; // 返回批操作类型字段。
  }

  @Override
  public Optional<Result> getGetResult() { // 获取GET批操作的结果，返回Optional包装的Result对象，仅在批操作类型为GET时有效。
    if (getResult == null) { // 检查GET结果字段是否为null，为null表示当前批操作不是GET操作。
      throw new IllegalStateException( // 抛出IllegalStateException异常，表示当前批操作结果不包含GET结果。
          CoreError.BATCH_RESULT_DOES_NOT_HAVE_GET_RESULT.buildMessage()); // 使用CoreError枚举构建详细的错误消息。
    }
    return getResult; // 返回GET结果字段（Optional<Result>）。
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告EI_EXPOSE_REP（将可变内部状态暴露给调用者），这里直接暴露scanResult引用，调用者可以修改列表内容，这是设计决策。
  @Override
  public List<Result> getScanResult() { // 获取SCAN批操作的结果，返回Result列表，仅在批操作类型为SCAN时有效。
    if (scanResult == null) { // 检查SCAN结果字段是否为null，为null表示当前批操作不是SCAN操作。
      throw new IllegalStateException( // 抛出IllegalStateException异常，表示当前批操作结果不包含SCAN结果。
          CoreError.BATCH_RESULT_DOES_NOT_HAVE_SCAN_RESULT.buildMessage()); // 使用CoreError枚举构建详细的错误消息。
    }
    return scanResult; // 返回SCAN结果字段（List<Result>）。
  }
}
