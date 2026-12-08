package xellenet.sikaledger.service;

import xellenet.sikaledger.domain.JournalEntry;
import xellenet.sikaledger.shared.domain.Money;

public interface TransferService {
    public JournalEntry transfer(Long fromAccountId, Long toAccountId, Money amount, String description);
}
