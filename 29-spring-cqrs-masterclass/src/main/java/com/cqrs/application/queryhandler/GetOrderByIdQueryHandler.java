package com.cqrs.application.queryhandler;

import com.cqrs.application.query.GetOrderByIdQuery;
import com.cqrs.cqrs.QueryHandler;
import com.cqrs.readmodel.OrderView;
import com.cqrs.readmodel.OrderViewRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
public class GetOrderByIdQueryHandler implements QueryHandler<GetOrderByIdQuery, OrderView> {

    private final OrderViewRepository orderViewRepository;

    public GetOrderByIdQueryHandler(OrderViewRepository orderViewRepository) {
        this.orderViewRepository = orderViewRepository;
    }

    @Override
    public OrderView handle(GetOrderByIdQuery query) {
        return orderViewRepository.findById(query.getOrderId()).orElse(null);
    }

    @Override
    public Class<GetOrderByIdQuery> getQueryType() {
        return GetOrderByIdQuery.class;
    }
}
