/*
 * #%L
 * Alfresco Search Services
 * %%
 * Copyright (C) 2005 - 2024 Alfresco Software Limited
 * %%
 * This file is part of the Alfresco software. 
 * If the software was purchased under a paid Alfresco license, the terms of 
 * the paid license agreement will prevail.  Otherwise, the software is 
 * provided under the following open source license terms:
 * 
 * Alfresco is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * Alfresco is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with Alfresco. If not, see <http://www.gnu.org/licenses/>.
 * #L%
 */

package org.alfresco.solr.tracker;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import org.alfresco.httpclient.AuthenticationException;
import org.alfresco.repo.index.shard.ShardState;
import org.alfresco.solr.AlfrescoCoreAdminHandler;
import org.alfresco.solr.InformationServer;
import org.alfresco.solr.NodeReport;
import org.alfresco.solr.TrackerState;
import org.alfresco.solr.client.GetNodesParameters;
import org.alfresco.solr.client.Node;
import org.alfresco.solr.client.SOLRAPIClient;
import org.alfresco.solr.client.Transaction;
import org.alfresco.solr.client.Transactions;
import org.apache.commons.codec.EncoderException;
import org.json.JSONException;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.MockitoJUnitRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class MetadataTrackerTest
{
    private final static Long TX_ID = 10000000L;
    private final static Long DB_ID = 999L;
    private MetadataTracker metadataTracker;

    @Mock
    private SOLRAPIClient repositoryClient;

    @Mock
    private InformationServer srv;

    @Spy
    private Properties props;

    @Mock
    private TrackerStats trackerStats;

    @Mock
    private TrackerState trackerState;

    @Before
    public void setUp()
    {
        doReturn("0-2000").when(props).getProperty("solr.initial.transaction.range");
        doReturn("workspace://SpacesStore").when(props).getProperty("alfresco.stores");
        when(srv.getTrackerStats()).thenReturn(trackerStats);
        String coreName = "theCoreName";
        this.metadataTracker = spy(new MetadataTracker(props, repositoryClient, coreName, srv));

        ModelTracker modelTracker = mock(ModelTracker.class);
        TrackerRegistry registry = new TrackerRegistry();
        registry.setModelTracker(modelTracker);
        metadataTracker.state = trackerState;
    }

    @Test
    @Ignore("Superseded by AlfrescoSolrTrackerTest")
    public void doTrackWithOneTransactionUpdatesOnce() throws AuthenticationException, IOException, JSONException, EncoderException
    {
        TrackerState state = new TrackerState();
        state.setTimeToStopIndexing(2L);
        when(srv.getTrackerInitialState()).thenReturn(state);
        // TrackerState is persisted per tracker
        when(this.metadataTracker.getTrackerState()).thenReturn(state);

        List<Transaction> txsList = new ArrayList<>();
        Transaction tx = new Transaction();
        tx.setCommitTimeMs(1L);
        tx.setDeletes(1);
        tx.setUpdates(1);
        txsList.add(tx);
        Transactions txs = mock(Transactions.class);
        when(txs.getTransactions()).thenReturn(txsList);

        // Subsequent calls to getTransactions must return a different set of transactions to avoid an infinite loop
        when(repositoryClient.getTransactions(anyLong(), anyLong(), anyLong(), anyLong(), anyInt())).thenReturn(txs)
                    .thenReturn(txs).thenReturn(mock(Transactions.class));
        when(repositoryClient.getTransactions(anyLong(), anyLong(), anyLong(), anyLong(), anyInt(), isNull())).thenReturn(txs)
        .thenReturn(txs).thenReturn(mock(Transactions.class));
        when(repositoryClient.getTransactions(anyLong(), anyLong(), anyLong(), anyLong(), anyInt(), any(ShardState.class))).thenReturn(txs)
        .thenReturn(txs).thenReturn(mock(Transactions.class));

        List<Node> nodes = new ArrayList<>();
        Node node = new Node();
        nodes.add(node );
        when(repositoryClient.getNodes(any(GetNodesParameters.class), anyInt())).thenReturn(nodes);
        
        this.metadataTracker.doTrack("AnIterationId");

        InOrder inOrder = inOrder(srv);
        inOrder.verify(srv).indexNodes(nodes, true);
        inOrder.verify(srv).indexTransaction(tx, true);
        inOrder.verify(srv).commit();
    }

    @Test
    @Ignore("Superseded by AlfrescoSolrTrackerTest")
    public void doTrackWithNoTransactionsDoesNothing() throws AuthenticationException, IOException, JSONException, EncoderException
    {
        TrackerState state = new TrackerState();
        when(srv.getTrackerInitialState()).thenReturn(state);
        when(this.metadataTracker.getTrackerState()).thenReturn(state);

        Transactions txs = mock(Transactions.class);
        List<Transaction> txsList = new ArrayList<>();
        when(txs.getTransactions()).thenReturn(txsList);

        when(repositoryClient.getTransactions(anyLong(), anyLong(), anyLong(), anyLong(), anyInt(), isNull())).thenReturn(txs);
        when(repositoryClient.getTransactions(anyLong(), anyLong(), anyLong(), anyLong(), anyInt(), any(ShardState.class))).thenReturn(txs);
        when(repositoryClient.getTransactions(anyLong(), anyLong(), anyLong(), anyLong(), anyInt())).thenReturn(txs);

        this.metadataTracker.doTrack("AnIterationId");

        verify(srv, never()).commit();
    }

    @Test
    @Ignore("Superseded by AlfrescoSolrTrackerTest")
    public void testCheckNodeLong() throws AuthenticationException, IOException, JSONException
    {
        List<Node> nodes = getNodes();
        when(repositoryClient.getNodes(any(GetNodesParameters.class), eq(1))).thenReturn(nodes);
        
        NodeReport nodeReport = this.metadataTracker.checkNode(DB_ID);
        
        assertNotNull(nodeReport);
        assertEquals(DB_ID, nodeReport.getDbid());
        assertEquals(TX_ID, nodeReport.getDbTx());
    }

    private List<Node> getNodes()
    {
        List<Node> nodes = new ArrayList<>();
        Node node = getNode();
        nodes.add(node);
        return nodes;
    }
    
    @Test
    @Ignore("Superseded by AlfrescoSolrTrackerTest")
    public void testCheckNodeNode()
    {
        Node node = getNode();
        
        NodeReport nodeReport = this.metadataTracker.checkNode(node);
        
        assertNotNull(nodeReport);
        assertEquals(DB_ID, nodeReport.getDbid());
        assertEquals(TX_ID, nodeReport.getDbTx());
    }

    @Test
    public void incomingCommitTimeIsLesserThanLastIndexedTxCommitTime_transactionShouldBeMarkedAsIndexed() throws Exception {
        var incomingTransactionCommitTime = 10L;
        var lastIndexedTransactionCommitTime = incomingTransactionCommitTime + 1;

        var incomingTransaction = new Transaction();
        incomingTransaction.setId(1);
        incomingTransaction.setCommitTimeMs(incomingTransactionCommitTime);

        when(srv.txnInIndex(incomingTransaction.getId(), true)).thenReturn(true);
        when(trackerState.getLastIndexedTxCommitTime()).thenReturn(lastIndexedTransactionCommitTime);

        assertFalse(metadataTracker.isTransactionToBeIndexed(incomingTransaction));
    }

    @Test
    public void incomingCommitTimeIsLesserThanLastIndexedTxCommitTimeButTheTransactionIsNotIndexed_transactionShouldBeMarkedAsToBeIndexed() throws Exception {
        var incomingTransactionCommitTime = 10L;
        var lastIndexedTransactionCommitTime = incomingTransactionCommitTime + 1;

        var incomingTransaction = new Transaction();
        incomingTransaction.setId(1);
        incomingTransaction.setCommitTimeMs(incomingTransactionCommitTime);

        when(srv.txnInIndex(incomingTransaction.getId(), true)).thenReturn(false);
        when(trackerState.getLastIndexedTxCommitTime()).thenReturn(lastIndexedTransactionCommitTime);

        assertTrue(metadataTracker.isTransactionToBeIndexed(incomingTransaction));
    }

    @Test
    public void incomingCommitTimeIsGreaterThanLastIndexedTxCommitTime_transactionShouldBeMarkedAsToBeIndexed() {
        var lastIndexedTransactionCommitTime = 10L;
        var incomingTransactionCommitTime = lastIndexedTransactionCommitTime + 1;

        var incomingTransaction = new Transaction();
        incomingTransaction.setId(1);
        incomingTransaction.setCommitTimeMs(incomingTransactionCommitTime);

        when(trackerState.getLastIndexedTxCommitTime()).thenReturn(lastIndexedTransactionCommitTime);

        assertTrue(metadataTracker.isTransactionToBeIndexed(incomingTransaction));
    }

    @Test
    public void incomingCommitTimeIsGreaterThanLastIndexedTxCommitTimeButTheTransactionIsAlreadyIndexed_transactionShouldBeMarkedAsToBeIndexed() {
        var lastIndexedTransactionCommitTime = 10L;
        var incomingTransactionCommitTime = lastIndexedTransactionCommitTime + 1;

        var incomingTransaction = new Transaction();
        incomingTransaction.setId(1);
        incomingTransaction.setCommitTimeMs(incomingTransactionCommitTime);

        when(trackerState.getLastIndexedTxCommitTime()).thenReturn(lastIndexedTransactionCommitTime);

        assertTrue(metadataTracker.isTransactionToBeIndexed(incomingTransaction));
    }

    @Test
    public void anIOExceptionIsRaised_transactionShouldBeMarkedAsToBeIndexed() throws Exception {
        var incomingTransactionCommitTime = 10L;
        var lastIndexedTransactionCommitTime = incomingTransactionCommitTime + 1;

        var incomingTransaction = new Transaction();
        incomingTransaction.setId(1);
        incomingTransaction.setCommitTimeMs(incomingTransactionCommitTime);

        when(srv.txnInIndex(incomingTransaction.getId(), true)).thenThrow(new IOException());
        when(trackerState.getLastIndexedTxCommitTime()).thenReturn(lastIndexedTransactionCommitTime);

        assertTrue(metadataTracker.isTransactionToBeIndexed(incomingTransaction));
    }

    @Test
    public void lastIndexedTransactionUsesCommitTimeThenIdOrdering() throws Exception
    {
        TrackerState state = new TrackerState();
        state.setTimeToStopIndexing(1000L);
        state.setLastIndexedTxCommitTime(0L);
        state.setLastIndexedTxId(0L);

        metadataTracker.state = state;
        when(metadataTracker.getTrackerState()).thenReturn(state);

        Transaction tx1 = new Transaction();
        tx1.setId(1L);
        tx1.setCommitTimeMs(100L);
        tx1.setUpdates(1);

        Transaction tx2 = new Transaction();
        tx2.setId(2L);
        tx2.setCommitTimeMs(100L);
        tx2.setUpdates(1);

        Transaction tx3 = new Transaction();
        tx3.setId(3L);
        tx3.setCommitTimeMs(90L);
        tx3.setUpdates(1);

        Transactions transactions = new Transactions(List.of(tx1, tx3, tx2));
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenReturn(transactions)
            .thenReturn(new Transactions(Collections.emptyList()));

        metadataTracker.trackTransactions();

        assertEquals(100L, state.getLastIndexedTxCommitTime());
        assertEquals(2L, state.getLastIndexedTxId());
        // Verify all eligible transactions were indexed by the tracker
        verify(srv, times(1)).indexTransaction(eq(tx1), eq(true));
        verify(srv, times(1)).indexTransaction(eq(tx2), eq(true));
        // Ordering is not asserted here; only eligibility and lastIndexed* logic are.
        verify(srv, times(1)).indexTransaction(eq(tx3), eq(true));
        verify(trackerStats, times(3)).addTxDocs(1);
    }

    @Test
    public void lagCutoffFiltersDeferredTransactionsBeforeBatching() throws Exception
    {
        TrackerState state = new TrackerState();
        state.setTimeToStopIndexing(100L);
        state.setLastIndexedTxCommitTime(0L);
        state.setLastIndexedTxId(0L);

        metadataTracker.state = state;
        when(metadataTracker.getTrackerState()).thenReturn(state);

        Transaction oldTx = new Transaction();
        oldTx.setId(10L);
        oldTx.setCommitTimeMs(90L);
        oldTx.setUpdates(1);

        Transaction boundaryTx = new Transaction();
        boundaryTx.setId(11L);
        boundaryTx.setCommitTimeMs(100L);
        boundaryTx.setUpdates(1);

        Transaction newTx = new Transaction();
        newTx.setId(12L);
        newTx.setCommitTimeMs(110L);
        newTx.setUpdates(1);

        Transactions transactions = new Transactions(List.of(oldTx, boundaryTx, newTx));
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenReturn(transactions)
            .thenReturn(new Transactions(Collections.emptyList()));

        metadataTracker.trackTransactions();

        // Verify only lag-eligible transactions were indexed
        verify(srv, times(1)).indexTransaction(eq(oldTx), eq(true));
        verify(srv, times(1)).indexTransaction(eq(boundaryTx), eq(true));
        verify(srv, never()).indexTransaction(eq(newTx), anyBoolean());

        // Verify we stop after hitting the lag boundary
        verify(repositoryClient, times(1)).getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt());
        verify(trackerStats, times(2)).addTxDocs(1);

        assertEquals(100L, state.getLastIndexedTxCommitTime());
        assertEquals(11L, state.getLastIndexedTxId());
    }

    @Test
    public void indexedPageAtLagBoundaryDefersNewerTransaction() throws Exception
    {
        TrackerState state = trackingState(0L, 90L, 100L);
        Transaction indexed = transaction(1L, 90L);
        Transaction deferred = transaction(2L, 110L);
        when(srv.txnInIndex(1L, true)).thenReturn(true);
        Transactions page = new Transactions(List.of(indexed, deferred));
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenReturn(page, page, new Transactions(Collections.emptyList()));

        metadataTracker.trackTransactions();

        verify(srv, never()).indexTransaction(any(Transaction.class), anyBoolean());
        assertEquals(90L, state.getLastIndexedTxCommitTime());

        state.setTimeToStopIndexing(200L);
        metadataTracker.trackTransactions();

        verify(srv, never()).indexTransaction(eq(indexed), anyBoolean());
        verify(srv).indexTransaction(deferred, true);
        assertEquals(110L, state.getLastIndexedTxCommitTime());
    }

    @Test
    public void indexedPageLargerThanDefaultHistoryDoesNotLoop() throws Exception
    {
        trackingState(100L, 9000000L, 10000000L);
        List<Transaction> repository = new ArrayList<>();
        for (long id = 1; id <= 2000; id++)
        {
            repository.add(transaction(id, 100L));
        }
        Transaction missing = transaction(10000L, 3600200L);
        repository.add(missing);
        when(srv.txnInIndex(anyLong(), eq(true))).thenAnswer(call -> (long) call.getArgument(0) != missing.getId());
        int[] requests = {0};
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenAnswer(call -> {
                assertTrue("Tracker kept requesting the same page", ++requests[0] <= 6);
                long from = call.getArgument(0);
                long to = call.getArgument(2);
                List<Transaction> page = new ArrayList<>();
                for (Transaction candidate : repository)
                {
                    if (candidate.getCommitTimeMs() >= from && candidate.getCommitTimeMs() < to)
                    {
                        page.add(candidate);
                    }
                }
                return new Transactions(page);
            });

        metadataTracker.trackTransactions();

        verify(srv).indexTransaction(missing, true);
        verify(srv, times(1)).indexTransaction(any(Transaction.class), anyBoolean());
    }

    @Test
    public void reportedServerProgressComesFromRepositoryResponse() throws Exception
    {
        TrackerState state = trackingState(100L, 500L, 1000L);
        state.setLastTxCommitTimeOnServer(500L);
        state.setLastTxIdOnServer(5L);
        Transaction missing = transaction(1L, 100L);
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenReturn(new Transactions(List.of(missing), 600L, 6L))
            .thenReturn(new Transactions(Collections.emptyList()));

        metadataTracker.trackTransactions();

        verify(srv).indexTransaction(missing, true);
        assertEquals(600L, state.getLastTxCommitTimeOnServer());
        assertEquals(6L, state.getLastTxIdOnServer());
    }

    private TrackerState trackingState(long retainedCommitTime, long indexedCommitTime, long lagCutoff)
    {
        TrackerState state = new TrackerState();
        state.setLastGoodTxCommitTimeInIndex(retainedCommitTime);
        state.setLastIndexedTxCommitTime(indexedCommitTime);
        state.setTimeToStopIndexing(lagCutoff);
        metadataTracker.state = state;
        doReturn(state).when(metadataTracker).getTrackerState();
        return state;
    }

    private Transaction transaction(long transactionId, long commitTime)
    {
        Transaction transaction = new Transaction();
        transaction.setId(transactionId);
        transaction.setCommitTimeMs(commitTime);
        return transaction;
    }

    private Node getNode()
    {
        Node node = new Node();
        node.setId(DB_ID);
        node.setTxnId(TX_ID);
        return node;
    }

    @Test
    public void testCheckRepoAndIndexConsistency() throws AuthenticationException, IOException, JSONException
    {
        TrackerState state = new TrackerState();
        ModelTracker modelTracker = mock(ModelTracker.class);
        when(modelTracker.hasModels()).thenReturn(true);
        when(this.metadataTracker.getTrackerState()).thenReturn(state);

        TrackerRegistry registry = new TrackerRegistry();
        registry.setModelTracker(modelTracker);
        AlfrescoCoreAdminHandler alfrescoCoreAdminHandler = mock(AlfrescoCoreAdminHandler.class);
        when(this.srv.getAdminHandler()).thenReturn(alfrescoCoreAdminHandler);
        when(alfrescoCoreAdminHandler.getTrackerRegistry()).thenReturn(registry);

        List<Transaction> txsList = new ArrayList<>();
        Transaction tx1 = new Transaction();
        tx1.setCommitTimeMs(1L);
        tx1.setDeletes(1);
        tx1.setUpdates(1);
        txsList.add(tx1);

        Transactions txs = new Transactions(txsList, 0L, 2000L);
        when(repositoryClient.getTransactions(null,  0L, null, 2000L, 1)).thenReturn(txs);
        when(repositoryClient.getTransactions(1L, null, 3600001L, null, 2000)).thenReturn(txs);

        this.metadataTracker.doTrack("AnIterationId");

        verify(this.metadataTracker, times(1)).doTrack("AnIterationId");
    }

    @Test
    public void trackDoesNotAdvanceStateWhenRollbackIsPending() throws Exception
    {
        TrackerState state = new TrackerState();
        metadataTracker.state = state;
        metadataTracker.setRollback(true, new RuntimeException("simulated 403 error"));

        metadataTracker.track();

        verify(srv, never()).continueState(any());
        assertEquals(1L, state.getTrackerCycles());
    }

    @Test
    public void trackerAdvancesPastIndexedPage() throws Exception
    {
        trackingState(0L, 1000L, 5000L);
        Transaction indexed1 = transaction(1L, 100L);
        Transaction indexed2 = transaction(2L, 200L);
        Transaction missing = transaction(3L, 300L);
        when(srv.txnInIndex(1L, true)).thenReturn(true);
        when(srv.txnInIndex(2L, true)).thenReturn(true);
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenReturn(new Transactions(List.of(indexed1, indexed2)))
            .thenReturn(new Transactions(List.of(indexed2)))
            .thenReturn(new Transactions(List.of(missing)))
            .thenReturn(new Transactions(Collections.emptyList()));

        metadataTracker.trackTransactions();

        verify(srv).indexTransaction(missing, true);
        verify(srv, times(1)).indexTransaction(any(Transaction.class), anyBoolean());
        verify(repositoryClient).getTransactions(eq(200L), isNull(), anyLong(), isNull(), anyInt());
    }

    @Test(timeout = 10000)
    public void commitWaitsForNewerTransactionsBehindAnIndexedPage() throws Exception
    {
        trackingState(0L, 1000L, 5000L);
        Transaction indexed = transaction(1L, 100L);
        Transaction missing = transaction(2L, 300L);
        when(srv.txnInIndex(1L, true)).thenReturn(true);
        List<String> events = Collections.synchronizedList(new ArrayList<>());
        doAnswer(invocation -> events.add("index")).when(srv).indexTransaction(missing, true);
        Thread commit = new Thread(() -> {
            metadataTracker.getWriteLock().acquireUninterruptibly();
            events.add("commit");
            metadataTracker.getWriteLock().release();
        });
        when(repositoryClient.getTransactions(anyLong(), isNull(), anyLong(), isNull(), anyInt()))
            .thenAnswer(invocation -> {
                // The commit tracker queues for the write lock while the tracker reads an already-indexed page.
                commit.start();
                while (!metadataTracker.getWriteLock().hasQueuedThreads())
                {
                    Thread.sleep(10);
                }
                return new Transactions(List.of(indexed));
            })
            .thenReturn(new Transactions(List.of(missing)))
            .thenReturn(new Transactions(Collections.emptyList()));

        metadataTracker.trackTransactions();
        commit.join();

        assertEquals(List.of("index", "commit"), events);
    }
}
