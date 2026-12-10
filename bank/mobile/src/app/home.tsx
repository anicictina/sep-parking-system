import { Redirect, useFocusEffect, useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { FlatList, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { ApiError, type Account, type HistoryItem } from '@/lib/api';
import { STATUS_LABELS, formatAmount, formatDateTime } from '@/lib/format';
import { useSession } from '@/lib/session';
import { Button, Card, ErrorText, colors } from '@/lib/ui';

export default function HomeScreen() {
  const router = useRouter();
  const { user, api, logout, handleAuthError } = useSession();
  const [account, setAccount] = useState<Account | null>(null);
  const [history, setHistory] = useState<HistoryItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [loadedAccount, loadedHistory] = await Promise.all([api.account(), api.payments()]);
      setAccount(loadedAccount);
      setHistory(loadedHistory);
    } catch (caught) {
      if (!(await handleAuthError(caught))) {
        setError(caught instanceof ApiError ? caught.message : 'Podaci nisu učitani.');
      }
    } finally {
      setLoading(false);
    }
  }, [api, handleAuthError]);

  // Reload whenever the screen is shown again, e.g. after a payment.
  useFocusEffect(
    useCallback(() => {
      if (user) load();
    }, [user, load]),
  );

  if (!user) {
    return <Redirect href="/" />;
  }

  return (
    <FlatList
      data={history}
      keyExtractor={(item, index) => `${item.reference}-${index}`}
      contentContainerStyle={styles.container}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
      ListHeaderComponent={
        <View>
          <Card style={styles.accountCard}>
            <Text style={styles.owner}>{user.fullName}</Text>
            <Text style={styles.accountNumber}>{account?.accountNumberFormatted ?? ' '}</Text>
            <Text style={styles.balanceLabel}>Raspoloživo stanje</Text>
            <Text style={styles.balance}>
              {account ? `${formatAmount(account.balance)} ${account.currency}` : '...'}
            </Text>
          </Card>
          <ErrorText>{error}</ErrorText>
          <Button title="IPS skeniraj" onPress={() => router.push('/scan')} />
          <Text style={styles.section}>Poslednja plaćanja</Text>
        </View>
      }
      ListEmptyComponent={loading ? undefined : <Text style={styles.empty}>Još nema plaćanja.</Text>}
      renderItem={({ item }) => (
        <View style={styles.item}>
          <View style={styles.itemMain}>
            <Text style={styles.itemPayee}>{item.payeeName}</Text>
            <Text style={styles.itemMeta}>
              {formatDateTime(item.timestamp)} · {STATUS_LABELS[item.status] ?? item.status}
            </Text>
          </View>
          <Text style={[styles.itemAmount, item.status !== 'SUCCEEDED' && styles.itemAmountInactive]}>
            -{formatAmount(item.amount)} {item.currency}
          </Text>
        </View>
      )}
      ListFooterComponent={<Button title="Odjava" variant="secondary" onPress={logout} />}
    />
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingBottom: 40 },
  accountCard: { backgroundColor: colors.primary, borderColor: colors.primary },
  owner: { color: colors.primaryText, fontSize: 18, fontWeight: '600' },
  accountNumber: { color: colors.primaryText, opacity: 0.8, marginTop: 2, fontSize: 14 },
  balanceLabel: { color: colors.primaryText, opacity: 0.8, marginTop: 16, fontSize: 13 },
  balance: { color: colors.primaryText, fontSize: 30, fontWeight: '700', marginTop: 2 },
  section: { fontSize: 15, fontWeight: '600', color: colors.text, marginTop: 24, marginBottom: 8 },
  empty: { color: colors.muted, paddingVertical: 12 },
  item: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 12,
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: colors.border,
  },
  itemMain: { flex: 1, paddingRight: 12 },
  itemPayee: { fontSize: 15, color: colors.text },
  itemMeta: { fontSize: 12, color: colors.muted, marginTop: 2 },
  itemAmount: { fontSize: 15, fontWeight: '600', color: colors.text },
  itemAmountInactive: { color: colors.muted, textDecorationLine: 'line-through' },
});
