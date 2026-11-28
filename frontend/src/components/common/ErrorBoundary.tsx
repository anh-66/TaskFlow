import { Component, ErrorInfo, ReactNode } from 'react';
import ErrorPage503 from './ErrorPage503';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  errorInfo?: ErrorInfo;
}

class ErrorBoundary extends Component<Props, State> {
  constructor(props: Props) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError(_: Error) {
    // Update state so the next render shows fallback UI.
    return { hasError: true };
  }

  override componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    // You can log error to an error reporting service
    console.error('ErrorBoundary caught an error', error, errorInfo);
    this.setState({ errorInfo });
  }

  override render() {
    if (this.state.hasError) {
      // Render fallback UI (503 page)
      return <ErrorPage503 />;
    }
    return this.props.children;
  }
}

export default ErrorBoundary;
