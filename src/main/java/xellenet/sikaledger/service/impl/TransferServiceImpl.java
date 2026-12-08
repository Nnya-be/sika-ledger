package xellenet.sikaledger.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import xellenet.sikaledger.domain.JournalEntry;
import xellenet.sikaledger.repository.AccountRepository;
import xellenet.sikaledger.service.PostingService;
import xellenet.sikaledger.service.TransferService;
import xellenet.sikaledger.shared.domain.Money;
import xellenet.sikaledger.shared.domain.PostingLine;

import java.util.List;

@RequiredArgsConstructor
@Service
public class TransferServiceImpl implements TransferService {
    private final AccountRepository accountRepository;
    private final PostingService postingService;
    private static final String ACCOUNT_NOT_FOUND = "No account found with the Id : ";

    @Override
    @Transactional
    public JournalEntry transfer(Long fromAccountId, Long toAccountId, Money amount, String description){
        if(description == null || description.isEmpty()){
            throw  new IllegalArgumentException("Description can't be null or empty");
        }
        if(amount.amount().signum() <= 0){
            throw new IllegalArgumentException("Amount cannot be 0 or negative number");
        }
        if(fromAccountId.equals(toAccountId)){
            throw new IllegalArgumentException("Operation cannot be performed on same accounts.");
        }
        lockAccount(Math.min(fromAccountId, toAccountId));
        lockAccount(Math.max(fromAccountId, toAccountId));

        return postingService.post(description, List.of(
                new PostingLine(fromAccountId, amount.negate()),
                new PostingLine(toAccountId, amount)
        ));

    }

    private void lockAccount(Long id){
         accountRepository.findByIdForUpdate(id).orElseThrow(
                () -> new IllegalArgumentException(ACCOUNT_NOT_FOUND + id)
        );
    }
}
