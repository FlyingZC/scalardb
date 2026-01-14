package com.scalar.db.common;

import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.api.CrudOperable;
import com.scalar.db.api.Result;
import com.scalar.db.exception.transaction.TransactionException;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.NotThreadSafe;

public abstract class AbstractCrudOperableScanner<E extends TransactionException> // 抽象类：为 CrudOperable.Scanner 提供通用的迭代器实现，用于遍历查询结果，支持延迟初始化迭代器实例，泛型 E 表示可能抛出的事务异常类型
    implements CrudOperable.Scanner<E> { // 实现 CrudOperable.Scanner 接口，提供标准的扫描器功能

  @LazyInit private ScannerIterator scannerIterator; // 延迟初始化的迭代器实例，使用 @LazyInit 注解确保线程安全的延迟加载，避免在不需要时创建迭代器

  @Override // 重写接口方法，提供迭代器访问能力
  @Nonnull // 注解保证返回值不为 null
  public Iterator<Result> iterator() { // 返回 Result 对象的迭代器，用于遍历扫描结果
    if (scannerIterator == null) { // 检查迭代器是否已初始化
      scannerIterator = new ScannerIterator(this); // 首次调用时创建 ScannerIterator 实例，传入当前扫描器对象
    }
    return scannerIterator; // 返回已创建的迭代器实例
  }

  @NotThreadSafe // 标注该类非线程安全，不能在多线程环境下并发使用
  public class ScannerIterator implements Iterator<Result> { // 内部类：实现 Iterator 接口，提供标准的迭代器功能，用于逐个遍历 Result 对象

    private final CrudOperable.Scanner<E> scanner; // 持有的底层扫描器引用，用于实际获取数据，final 确保引用不可变
    private Result next; // 缓存下一个结果对象，用于实现预读取机制，支持 hasNext() 和 next() 的正常工作

    public ScannerIterator(CrudOperable.Scanner<E> scanner) { // 构造函数：初始化迭代器，传入底层的扫描器对象
      this.scanner = Objects.requireNonNull(scanner); // 使用 Objects.requireNonNull 确保传入的扫描器不为 null，否则抛出 NullPointerException
    }

    @Override // 重写 Iterator 接口方法
    public boolean hasNext() { // 检查是否还有下一个结果可遍历
      if (next != null) { // 如果已缓存下一个结果，说明还有数据
        return true; // 返回 true 表示还有元素
      }

      try { // 尝试获取下一个结果，需要捕获可能的事务异常
        return (next = scanner.one().orElse(null)) != null; // 调用底层扫描器的 one() 方法获取单个结果，如果没有则返回 null，同时将结果缓存到 next 字段中，返回是否成功获取到结果
      } catch (TransactionException e) { // 捕获事务异常
        throw new RuntimeException(e.getMessage(), e); // 将事务异常包装为 RuntimeException 抛出，因为 Iterator 接口不支持受检异常
      }
    }

    @Override // 重写 Iterator 接口方法
    public Result next() { // 获取下一个结果对象
      if (!hasNext()) { // 先检查是否还有下一个元素
        throw new NoSuchElementException(); // 如果没有元素，抛出 NoSuchElementException 异常
      }

      Result ret = next; // 将缓存的下一个结果保存到临时变量
      next = null; // 清空缓存，为下一次获取做准备
      return ret; // 返回保存的结果对象
    }
  }
}
