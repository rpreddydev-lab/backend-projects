package com.cqrs.application.queryhandler;

import com.cqrs.application.query.GetOrdersByCustomerQuery;
import com.cqrs.cqrs.QueryHandler;
import com.cqrs.readmodel.OrderView;
import com.cqrs.readmodel.OrderViewRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@Transactional(readOnly = true)
public class GetOrdersByCustomerQueryHandler implements QueryHandler<GetOrdersByCustomerQuery, List<OrderView>> {

    private final OrderViewRepository orderViewRepository;

    public GetOrdersByCustomerQueryHandler(OrderViewRepository orderViewRepository) {
        this.orderViewRepository = orderViewRepository;
    }

    @Override
    public List<OrderView> handle(GetOrdersByCustomerQuery query) {
        return orderViewRepository.findByCustomerIdOrderByCreatedAtDesc(query.getCustomerId());
    }

    @Override
    public Class<GetOrdersByCustomerQuery> getQueryType() {
        return GetOrdersByCustomerQuery.class;
    }
}
