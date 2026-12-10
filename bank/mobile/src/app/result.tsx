import { useLocalSearchParams, useRouter } from 'expo-router';
import { ScrollView, StyleSheet, Text } from 'react-native';
import type { PaymentResult } from '@/lib/api';
import { formatAmount, formatDateTime } from '@/lib/format';
import { Button, Card, Row, colors } from '@/lib/ui';

export default function ResultScreen() {
  const router = useRouter();
  const { result: raw } = useLocalSearchParams<{ result: string }>();
  const result = raw ? (JSON.parse(raw) as PaymentResult) : null;
  const succeeded = result?.status === 'SUCCEEDED';

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <Text style={[styles.icon, { color: succeeded ? colors.success : colors.danger }]}>{succeeded ? '✓' : '✕'}</Text>
      <Text style={styles.title}>{succeeded ? 'Plaćanje je uspešno' : 'Plaćanje je odbijeno'}</Text>
      <Text style={styles.subtitle}>
        {succeeded
          ? 'Stranica za plaćanje će vas automatski vratiti prodavcu.'
          : 'Na računu nema dovoljno sredstava. Prodavac je obavešten da plaćanje nije uspelo.'}
      </Text>

      {result ? (
        <Card>
          <Row label="Iznos" value={`${formatAmount(result.amount)} ${result.currency}`} />
          <Row label="Primalac" value={result.payeeName} />
          <Row label="Račun primaoca" value={result.payeeAccount} />
          <Row label="Poziv na broj" value={result.reference} />
          <Row label="Vreme" value={formatDateTime(result.timestamp)} />
          <Row label="ID transakcije" value={result.transactionId} />
          <Row label="Stanje posle plaćanja" value={`${formatAmount(result.balanceAfter)} RSD`} />
        </Card>
      ) : null}

      <Button title="Na početnu" onPress={() => router.dismissTo('/home')} />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingBottom: 40 },
  icon: { fontSize: 64, textAlign: 'center', marginTop: 12 },
  title: { fontSize: 22, fontWeight: '700', textAlign: 'center', color: colors.text },
  subtitle: { fontSize: 14, textAlign: 'center', color: colors.muted, marginTop: 6, marginBottom: 20 },
});
