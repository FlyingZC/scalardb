package com.scalar.db.util;

import com.google.common.collect.ImmutableSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Spliterator;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

@Immutable
public class ImmutableLinkedHashSet<E> extends LinkedHashSet<E> { // 不可变的LinkedHashSet实现类，继承自LinkedHashSet但内部使用Guava的ImmutableSet来存储数据，确保线程安全和不可变性，在ScalarDB框架中用于需要保证数据不被修改的集合场景

  private final ImmutableSet<E> data; // 内部使用Guava的ImmutableSet来存储实际数据，确保集合的不可变性，所有数据操作都委托给这个字段

  public ImmutableLinkedHashSet(Collection<? extends E> data) { // 构造函数，接收一个集合参数并创建不可变的LinkedHashSet实例
    super(0); // 调用父类LinkedHashSet的构造函数，传入初始容量0，因为实际数据存储在ImmutableSet中，不需要父类的存储空间
    this.data = ImmutableSet.copyOf(data); // 使用Guava的ImmutableSet.copyOf方法创建传入集合的不可变副本，确保外部无法修改内部数据
  }

  @Override
  public Spliterator<E> spliterator() { // 重写spliterator方法，返回集合的分割迭代器，用于并行遍历集合元素
    return data.spliterator(); // 委托给内部ImmutableSet的spliterator方法，返回适用于并行处理的迭代器
  }

  @Override
  public Iterator<E> iterator() { // 重写iterator方法，返回集合的迭代器，用于顺序遍历集合元素
    return data.iterator(); // 委托给内部ImmutableSet的iterator方法，返回不可修改的迭代器
  }

  @Override
  public int size() { // 重写size方法，返回集合中元素的数量
    return data.size(); // 委托给内部ImmutableSet的size方法，获取元素数量
  }

  @Override
  public boolean isEmpty() { // 重写isEmpty方法，判断集合是否为空
    return data.isEmpty(); // 委托给内部ImmutableSet的isEmpty方法，检查集合是否不包含任何元素
  }

  @Override
  public boolean contains(Object o) { // 重写contains方法，判断集合是否包含指定元素
    return data.contains(o); // 委托给内部ImmutableSet的contains方法，检查元素是否存在
  }

  @Override
  public boolean add(E e) { // 重写add方法，尝试向集合中添加元素
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许添加元素
  }

  @Override
  public boolean remove(Object o) { // 重写remove方法，尝试从集合中移除指定元素
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许移除元素
  }

  @Override
  public void clear() { // 重写clear方法，尝试清空集合
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许清空
  }

  @Override
  public Object clone() { // 重写clone方法，尝试克隆集合
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许克隆
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，判断两个集合是否相等
    if (o == this) { // 首先判断是否是同一个对象引用
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof Set)) { // 判断传入对象是否是Set类型
      return false; // 如果不是Set类型，返回false
    }
    return data.equals(o); // 委托给内部ImmutableSet的equals方法，比较集合内容是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，返回集合的哈希码值
    return data.hashCode(); // 委托给内部ImmutableSet的hashCode方法，计算哈希码
  }

  @Override
  public boolean removeAll(Collection<?> c) { // 重写removeAll方法，尝试移除集合中所有在指定集合中存在的元素
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许批量移除元素
  }

  @Override
  public Object[] toArray() { // 重写toArray方法，将集合转换为Object数组
    return data.toArray(); // 委托给内部ImmutableSet的toArray方法，返回包含所有元素的数组
  }

  @Override
  public <T> T[] toArray(@Nonnull T[] a) { // 重写toArray方法，将集合转换为指定类型的数组
    return data.toArray(a); // 委托给内部ImmutableSet的toArray方法，返回指定类型的数组
  }

  @Override
  public boolean containsAll(@Nonnull Collection<?> c) { // 重写containsAll方法，判断集合是否包含指定集合中的所有元素
    return data.containsAll(c); // 委托给内部ImmutableSet的containsAll方法，检查是否包含所有元素
  }

  @Override
  public boolean addAll(@Nonnull Collection<? extends E> c) { // 重写addAll方法，尝试将指定集合中的所有元素添加到当前集合
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许批量添加元素
  }

  @Override
  public boolean retainAll(@Nonnull Collection<?> c) { // 重写retainAll方法，尝试保留集合中只在指定集合中存在的元素
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许修改元素
  }

  @Override
  public String toString() { // 重写toString方法，返回集合的字符串表示
    return data.toString(); // 委托给内部ImmutableSet的toString方法，返回集合内容的字符串形式
  }

  @Override
  public boolean removeIf(Predicate<? super E> filter) { // 重写removeIf方法，尝试移除满足指定谓词条件的所有元素
    throw new UnsupportedOperationException(); // 抛出UnsupportedOperationException异常，因为这是不可变集合，不允许条件移除元素
  }

  @Override
  public Stream<E> stream() { // 重写stream方法，返回集合的顺序流，用于函数式编程操作
    return data.stream(); // 委托给内部ImmutableSet的stream方法，返回顺序流
  }

  @Override
  public Stream<E> parallelStream() { // 重写parallelStream方法，返回集合的并行流，用于并行处理集合元素
    return data.parallelStream(); // 委托给内部ImmutableSet的parallelStream方法，返回并行流
  }

  @Override
  public void forEach(Consumer<? super E> action) { // 重写forEach方法，对集合中的每个元素执行指定的操作
    data.forEach(action); // 委托给内部ImmutableSet的forEach方法，遍历所有元素并执行操作
  }
}
