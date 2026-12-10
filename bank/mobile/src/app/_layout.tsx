import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { SessionProvider } from '@/lib/session';
import { colors } from '@/lib/ui';

export default function RootLayout() {
  return (
    <SessionProvider>
      <StatusBar style="light" />
      <Stack
        screenOptions={{
          headerStyle: { backgroundColor: colors.primary },
          headerTintColor: colors.primaryText,
          contentStyle: { backgroundColor: colors.background },
        }}
      >
        <Stack.Screen name="index" options={{ title: 'SEP Banka' }} />
        <Stack.Screen name="home" options={{ title: 'Moj račun', headerBackVisible: false }} />
        <Stack.Screen name="scan" options={{ title: 'IPS skeniraj' }} />
        <Stack.Screen name="confirm" options={{ title: 'Potvrda plaćanja' }} />
        <Stack.Screen name="result" options={{ title: 'Rezultat', headerBackVisible: false, gestureEnabled: false }} />
      </Stack>
    </SessionProvider>
  );
}
