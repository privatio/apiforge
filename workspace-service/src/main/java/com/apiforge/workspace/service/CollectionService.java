package com.apiforge.workspace.service;

import com.apiforge.workspace.domain.CollectionEntity;
import com.apiforge.workspace.domain.CollectionRepository;
import com.apiforge.workspace.domain.RequestType;
import com.apiforge.workspace.domain.SavedRequestEntity;
import com.apiforge.workspace.domain.SavedRequestRepository;
import com.apiforge.workspace.dto.Dtos.CollectionInput;
import com.apiforge.workspace.dto.Dtos.CollectionView;
import com.apiforge.workspace.dto.Dtos.RequestInput;
import com.apiforge.workspace.dto.Dtos.RequestView;
import com.apiforge.workspace.exception.ConflictException;
import com.apiforge.workspace.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Collections and the saved requests they contain. */
@Service
public class CollectionService {

    private final CollectionRepository collections;
    private final SavedRequestRepository requests;

    public CollectionService(CollectionRepository collections, SavedRequestRepository requests) {
        this.collections = collections;
        this.requests = requests;
    }

    // ----- collections -----

    @Transactional(readOnly = true)
    public List<CollectionView> list() {
        return collections.findAllByOrderByCreatedAtAsc().stream().map(CollectionView::from).toList();
    }

    @Transactional
    public CollectionView create(CollectionInput in) {
        if (collections.existsByNameIgnoreCase(in.name().trim())) {
            throw new ConflictException("A collection named '" + in.name().trim() + "' already exists");
        }
        return CollectionView.from(collections.save(new CollectionEntity(in.name().trim(), in.description())));
    }

    @Transactional(readOnly = true)
    public CollectionView get(UUID id) {
        return CollectionView.from(find(id));
    }

    @Transactional
    public CollectionView update(UUID id, CollectionInput in) {
        CollectionEntity c = find(id);
        collections.findByNameIgnoreCase(in.name().trim())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("A collection named '" + in.name().trim() + "' already exists");
                });
        c.update(in.name().trim(), in.description());
        return CollectionView.from(collections.save(c));
    }

    @Transactional
    public void delete(UUID id) {
        collections.delete(find(id)); // saved requests are removed by ON DELETE CASCADE
    }

    // ----- saved requests -----

    @Transactional(readOnly = true)
    public List<RequestView> listRequests(UUID collectionId) {
        find(collectionId);
        return requests.findByCollectionIdOrderByPositionAsc(collectionId).stream()
                .map(RequestView::from).toList();
    }

    @Transactional
    public RequestView addRequest(UUID collectionId, RequestInput in) {
        find(collectionId);
        SavedRequestEntity r = new SavedRequestEntity(collectionId, requests.maxPosition(collectionId) + 1);
        apply(r, in);
        return RequestView.from(requests.save(r));
    }

    @Transactional
    public RequestView updateRequest(UUID collectionId, UUID requestId, RequestInput in) {
        find(collectionId);
        SavedRequestEntity r = findRequest(collectionId, requestId);
        apply(r, in);
        return RequestView.from(requests.save(r));
    }

    @Transactional
    public void deleteRequest(UUID collectionId, UUID requestId) {
        find(collectionId);
        requests.delete(findRequest(collectionId, requestId));
    }

    private void apply(SavedRequestEntity r, RequestInput in) {
        RequestType type = in.type();
        r.apply(in.name().trim(), type, in.method(), in.url().trim(), in.headers(), in.body(),
                in.soapAction(), in.timeoutMs());
    }

    private CollectionEntity find(UUID id) {
        return collections.findById(id)
                .orElseThrow(() -> new NotFoundException("Collection not found: " + id));
    }

    private SavedRequestEntity findRequest(UUID collectionId, UUID requestId) {
        return requests.findByIdAndCollectionId(requestId, collectionId)
                .orElseThrow(() -> new NotFoundException("Request not found: " + requestId));
    }
}
